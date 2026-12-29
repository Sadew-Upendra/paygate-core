package com.paygate.payment;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {"paygate.acquirer.mode=stub", "paygate.outbox.enabled=false"})
@AutoConfigureMockMvc
@Testcontainers
class PaymentFlowTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @Container
    @ServiceConnection(name = "redis")
    static GenericContainer<?> redis = new GenericContainer<>("redis:7-alpine").withExposedPorts(6379);

    private static final String TOKEN = "dev-internal-token-change-me-32chars";

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;
    @Autowired JdbcTemplate jdbc;

    private MockHttpServletRequestBuilder request(UUID merchant, String path, String key, String body) {
        MockHttpServletRequestBuilder b = post(path)
                .header("X-Internal-Token", TOKEN)
                .header("X-Merchant-Id", merchant.toString());
        if (key != null) b.header("Idempotency-Key", key);
        if (body != null) b.contentType(MediaType.APPLICATION_JSON).content(body);
        return b;
    }

    private JsonNode json(MockHttpServletRequestBuilder builder, int expectedStatus) throws Exception {
        String res = mvc.perform(builder).andExpect(status().is(expectedStatus))
                .andReturn().getResponse().getContentAsString();
        return mapper.readTree(res);
    }

    private String body(long amount, String token, String capture) {
        return "{\"amount\":" + amount + ",\"currency\":\"USD\",\"paymentMethod\":\"" + token
                + "\",\"captureMethod\":\"" + capture + "\"}";
    }

    private String newKey() {
        return "key-" + UUID.randomUUID();
    }

    private String paymentStatus(UUID merchant, String id) throws Exception {
        String res = mvc.perform(get("/v1/payments/" + id)
                        .header("X-Internal-Token", TOKEN).header("X-Merchant-Id", merchant.toString()))
                .andReturn().getResponse().getContentAsString();
        return mapper.readTree(res).get("status").asText();
    }

    @Test
    void authorizeCaptureThenVoidIsRejected() throws Exception {
        UUID merchant = UUID.randomUUID();
        JsonNode p = json(request(merchant, "/v1/payments", newKey(), body(1500, "tok_visa", "MANUAL")), 201);
        assertEquals("AUTHORIZED", p.get("status").asText());
        String id = p.get("id").asText();

        JsonNode captured = json(request(merchant, "/v1/payments/" + id + "/capture", null, null), 200);
        assertEquals("CAPTURED", captured.get("status").asText());

        mvc.perform(request(merchant, "/v1/payments/" + id + "/void", null, null))
                .andExpect(status().isConflict());

        JsonNode events = mapper.readTree(mvc.perform(get("/v1/payments/" + id + "/events")
                        .header("X-Internal-Token", TOKEN).header("X-Merchant-Id", merchant.toString()))
                .andReturn().getResponse().getContentAsString());
        assertEquals(4, events.size());   // created, authorized, capture started, captured
    }

    @Test
    void automaticCaptureAndDecline() throws Exception {
        UUID merchant = UUID.randomUUID();
        JsonNode ok = json(request(merchant, "/v1/payments", newKey(), body(2000, "tok_visa", "AUTOMATIC")), 201);
        assertEquals("CAPTURED", ok.get("status").asText());

        JsonNode declined = json(request(merchant, "/v1/payments", newKey(), body(2000, "tok_declined", "AUTOMATIC")), 201);
        assertEquals("DECLINED", declined.get("status").asText());
        assertEquals("card_declined", declined.get("failureCode").asText());
    }

    @Test
    void sameKeyReplaysAndDifferentBodyIsRejected() throws Exception {
        UUID merchant = UUID.randomUUID();
        String key = newKey();
        JsonNode first = json(request(merchant, "/v1/payments", key, body(900, "tok_visa", "MANUAL")), 201);

        String replay = mvc.perform(request(merchant, "/v1/payments", key, body(900, "tok_visa", "MANUAL")))
                .andExpect(status().isCreated())
                .andExpect(header().string("Idempotent-Replayed", "true"))
                .andReturn().getResponse().getContentAsString();
        assertEquals(first.get("id").asText(), mapper.readTree(replay).get("id").asText());

        mvc.perform(request(merchant, "/v1/payments", key, body(901, "tok_visa", "MANUAL")))
                .andExpect(status().isUnprocessableEntity());
    }

    @Test
    void missingIdempotencyKeyIsRejected() throws Exception {
        mvc.perform(request(UUID.randomUUID(), "/v1/payments", null, body(100, "tok_visa", "MANUAL")))
                .andExpect(status().isBadRequest());
    }

    @Test
    void otherMerchantCannotSeePayment() throws Exception {
        UUID owner = UUID.randomUUID();
        JsonNode p = json(request(owner, "/v1/payments", newKey(), body(500, "tok_visa", "MANUAL")), 201);
        mvc.perform(get("/v1/payments/" + p.get("id").asText())
                        .header("X-Internal-Token", TOKEN).header("X-Merchant-Id", UUID.randomUUID().toString()))
                .andExpect(status().isNotFound());
    }

    @Test
    void acquirerTimeoutMarksPaymentFailed() throws Exception {
        JsonNode p = json(request(UUID.randomUUID(), "/v1/payments", newKey(), body(700, "tok_timeout", "AUTOMATIC")), 201);
        assertEquals("FAILED", p.get("status").asText());
    }

    @Test
    void partialThenFullRefundAndOutboxEvents() throws Exception {
        UUID merchant = UUID.randomUUID();
        JsonNode p = json(request(merchant, "/v1/payments", newKey(), body(5000, "tok_visa", "AUTOMATIC")), 201);
        String id = p.get("id").asText();
        String refundsPath = "/v1/payments/" + id + "/refunds";

        JsonNode r1 = json(request(merchant, refundsPath, newKey(), "{\"amount\":1500,\"reason\":\"damaged\"}"), 201);
        assertEquals("SUCCEEDED", r1.get("status").asText());
        assertEquals("PARTIALLY_REFUNDED", paymentStatus(merchant, id));

        mvc.perform(request(merchant, refundsPath, newKey(), "{\"amount\":4000}"))
                .andExpect(status().isBadRequest());   // only 3500 left

        JsonNode r2 = json(request(merchant, refundsPath, newKey(), null), 201);   // empty body = refund the rest
        assertEquals(3500, r2.get("amount").asLong());
        assertEquals("REFUNDED", paymentStatus(merchant, id));

        // one capture event + two refund events waiting for the ledger
        Integer events = jdbc.queryForObject("select count(*) from outbox_events where aggregate_id = ?",
                Integer.class, UUID.fromString(id));
        assertEquals(3, events);
    }

    @Test
    void cannotRefundAnUncapturedPayment() throws Exception {
        UUID merchant = UUID.randomUUID();
        JsonNode p = json(request(merchant, "/v1/payments", newKey(), body(1000, "tok_visa", "MANUAL")), 201);
        mvc.perform(request(merchant, "/v1/payments/" + p.get("id").asText() + "/refunds", newKey(), null))
                .andExpect(status().isConflict());
    }

    @Test
    void refundIsIdempotent() throws Exception {
        UUID merchant = UUID.randomUUID();
        JsonNode p = json(request(merchant, "/v1/payments", newKey(), body(2000, "tok_visa", "AUTOMATIC")), 201);
        String path = "/v1/payments/" + p.get("id").asText() + "/refunds";
        String key = newKey();

        JsonNode first = json(request(merchant, path, key, "{\"amount\":500}"), 201);
        String replay = mvc.perform(request(merchant, path, key, "{\"amount\":500}"))
                .andExpect(status().isCreated())
                .andExpect(header().string("Idempotent-Replayed", "true"))
                .andReturn().getResponse().getContentAsString();
        assertEquals(first.get("id").asText(), mapper.readTree(replay).get("id").asText());
    }
}