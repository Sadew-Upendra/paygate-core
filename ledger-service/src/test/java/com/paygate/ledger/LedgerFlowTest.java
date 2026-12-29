package com.paygate.ledger;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
class LedgerFlowTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    private static final String TOKEN = "dev-internal-token-change-me-32chars";

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;
    @Autowired JdbcTemplate jdbc;
    @Autowired TransactionTemplate tx;

    private String body(String reference, String type, UUID merchant, UUID payment, UUID refund, long amount) {
        return "{\"reference\":\"%s\",\"type\":\"%s\",\"merchantId\":\"%s\",\"paymentId\":\"%s\",\"refundId\":%s,\"currency\":\"USD\",\"amount\":%d}"
                .formatted(reference, type, merchant, payment, refund == null ? "null" : "\"" + refund + "\"", amount);
    }

    private JsonNode post(String body, int expectedStatus) throws Exception {
        String res = mvc.perform(MockMvcRequestBuilders.post("/internal/ledger/post").header("X-Internal-Token", TOKEN)
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().is(expectedStatus)).andReturn().getResponse().getContentAsString();
        return mapper.readTree(res);
    }

    private JsonNode getJson(String path, UUID merchant) throws Exception {
        String res = mvc.perform(get(path).header("X-Internal-Token", TOKEN).header("X-Merchant-Id", merchant.toString()))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return mapper.readTree(res);
    }

    @Test
    void captureRefundBalanceAndSettlement() throws Exception {
        UUID merchant = UUID.randomUUID();
        UUID payment = UUID.randomUUID();
        UUID refund = UUID.randomUUID();

        post(body("capture:" + payment, "CAPTURE", merchant, payment, null, 10_000), 200);
        assertEquals(9_680, getJson("/v1/ledger/balance?currency=USD", merchant).get("merchantPayable").asLong());

        post(body("refund:" + refund, "REFUND", merchant, payment, refund, 2_000), 200);
        assertEquals(7_680, getJson("/v1/ledger/balance?currency=USD", merchant).get("merchantPayable").asLong());

        JsonNode report = getJson("/v1/settlements?currency=USD", merchant);
        JsonNode day = report.get("days").get(0);
        assertEquals(1, day.get("captures").asLong());
        assertEquals(10_000, day.get("gross").asLong());
        assertEquals(320, day.get("fees").asLong());
        assertEquals(1, day.get("refunds").asLong());
        assertEquals(2_000, day.get("refunded").asLong());
        assertEquals(7_680, day.get("net").asLong());
        assertEquals(7_680, report.get("totalNet").asLong());

        mvc.perform(get("/v1/settlements/report.csv?currency=USD")
                        .header("X-Internal-Token", TOKEN).header("X-Merchant-Id", merchant.toString()))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith("text/csv"))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("date,currency,captures,gross")));

        assertEquals(0, getJson("/v1/ledger/balance?currency=USD", UUID.randomUUID()).get("merchantPayable").asLong());
    }

    @Test
    void postingTheSameReferenceTwiceIsIdempotent() throws Exception {
        UUID merchant = UUID.randomUUID();
        UUID payment = UUID.randomUUID();
        String body = body("capture:" + payment, "CAPTURE", merchant, payment, null, 5_000);

        String first = post(body, 200).get("entryId").asText();
        String second = post(body, 200).get("entryId").asText();

        assertEquals(first, second);
        assertEquals(4_825, getJson("/v1/ledger/balance?currency=USD", merchant).get("merchantPayable").asLong());   // posted once: 5000 - 175
    }

    @Test
    void rejectsInvalidRequests() throws Exception {
        UUID merchant = UUID.randomUUID();
        UUID payment = UUID.randomUUID();
        post(body("capture:x" + payment, "CAPTURE", merchant, payment, null, 0), 400);
        post(body("refund:x" + payment, "REFUND", merchant, payment, null, 100), 400);   // refundId missing
    }

    @Test
    void databaseRefusesUnbalancedEntries() {
        UUID merchant = UUID.randomUUID();
        UUID account = UUID.randomUUID();
        UUID entry = UUID.randomUUID();
        assertThrows(RuntimeException.class, () -> tx.executeWithoutResult(status -> {
            jdbc.update("insert into accounts (id, code, type, merchant_id, currency, created_at) values (?, 'TEST', 'ASSET', ?, 'USD', now())",
                    account, merchant);
            jdbc.update("insert into journal_entries (id, reference, type, merchant_id, payment_id, currency, description, created_at) values (?, ?, 'CAPTURE', ?, ?, 'USD', 'x', now())",
                    entry, "bad:" + entry, merchant, UUID.randomUUID());
            jdbc.update("insert into journal_lines (id, entry_id, account_id, direction, amount) values (?, ?, ?, 'DEBIT', 100)",
                    UUID.randomUUID(), entry, account);   // debit only: commit must fail
        }));
    }

    @Test
    void ledgerIsAppendOnly() throws Exception {
        UUID merchant = UUID.randomUUID();
        UUID payment = UUID.randomUUID();
        post(body("capture:" + payment, "CAPTURE", merchant, payment, null, 1_000), 200);

        assertThrows(RuntimeException.class, () -> jdbc.update("update journal_entries set description = 'tampered'"));
        assertThrows(RuntimeException.class, () -> jdbc.update("delete from journal_lines"));
    }
}
