package com.paygate.vault;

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
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
class TokenFlowTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    private static final String TOKEN = "dev-internal-token-change-me-32chars";

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;
    @Autowired JdbcTemplate jdbc;

    private String card(String number) {
        return "{\"number\":\"" + number + "\",\"expMonth\":12,\"expYear\":2099,\"cvc\":\"123\"}";
    }

    private MockHttpServletRequestBuilder tokenize(UUID merchant, String body) {
        return post("/v1/tokens").header("X-Internal-Token", TOKEN).header("X-Merchant-Id", merchant.toString())
                .contentType(MediaType.APPLICATION_JSON).content(body);
    }

    private MockHttpServletRequestBuilder detokenize(UUID merchant, String tokenId) {
        return post("/internal/tokens/detokenize").header("X-Internal-Token", TOKEN)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"token\":\"" + tokenId + "\",\"merchantId\":\"" + merchant + "\"}");
    }

    @Test
    void storesOnlyCiphertextAndNeverReturnsPan() throws Exception {
        UUID merchant = UUID.randomUUID();
        String res = mvc.perform(tokenize(merchant, card("4242 4242 4242 4242")))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        JsonNode json = mapper.readTree(res);

        assertTrue(json.get("id").asText().startsWith("tok_"));
        assertEquals("4242", json.get("last4").asText());
        assertEquals("visa", json.get("brand").asText());
        assertFalse(res.contains("4242424242424242"));

        String stored = jdbc.queryForObject("select pan_ciphertext from cards where id = ?",
                String.class, json.get("id").asText());
        assertFalse(stored.contains("4242424242424242"));
    }

    @Test
    void detokenizeRoundTripAndMerchantIsolation() throws Exception {
        UUID owner = UUID.randomUUID();
        String id = mapper.readTree(mvc.perform(tokenize(owner, card("5555555555554444")))
                .andReturn().getResponse().getContentAsString()).get("id").asText();

        String res = mvc.perform(detokenize(owner, id)).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertEquals("5555555555554444", mapper.readTree(res).get("pan").asText());

        mvc.perform(detokenize(UUID.randomUUID(), id)).andExpect(status().isNotFound());
    }

    @Test
    void rejectsRealLookingAndInvalidCards() throws Exception {
        UUID merchant = UUID.randomUUID();
        mvc.perform(tokenize(merchant, card("4111111111111111"))).andExpect(status().isBadRequest());  // valid Luhn, not a test card
        mvc.perform(tokenize(merchant, card("4242424242424241"))).andExpect(status().isBadRequest());  // bad Luhn
    }

    @Test
    void internalEndpointNeedsInternalToken() throws Exception {
        mvc.perform(post("/internal/tokens/detokenize").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"token\":\"tok_x\",\"merchantId\":\"" + UUID.randomUUID() + "\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void deleteRemovesToken() throws Exception {
        UUID merchant = UUID.randomUUID();
        String id = mapper.readTree(mvc.perform(tokenize(merchant, card("4242424242424242")))
                .andReturn().getResponse().getContentAsString()).get("id").asText();

        mvc.perform(delete("/v1/tokens/" + id).header("X-Internal-Token", TOKEN)
                .header("X-Merchant-Id", merchant.toString())).andExpect(status().isNoContent());
        mvc.perform(detokenize(merchant, id)).andExpect(status().isNotFound());
    }
}