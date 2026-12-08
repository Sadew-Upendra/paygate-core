package com.paygate.merchant;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
class MerchantFlowTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    private static final String TOKEN = "dev-internal-token-change-me-32chars";
    private static final String BODY =
            "{\"businessName\":\"Acme Ltd\",\"email\":\"owner@acme.test\",\"country\":\"LK\"}";

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;

    @Test
    void onboardVerifyRevokeFlow() throws Exception {
        String res = mvc.perform(post("/v1/merchants").header("X-Internal-Token", TOKEN)
                        .contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        JsonNode json = mapper.readTree(res);
        String secret = json.at("/apiKey/secret").asText();
        String keyId = json.at("/apiKey/id").asText();
        String merchantId = json.at("/merchant/id").asText();
        assertTrue(secret.startsWith("sk_test_"));

        // duplicate email
        mvc.perform(post("/v1/merchants").header("X-Internal-Token", TOKEN)
                        .contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isConflict());

        // verify works
        String verifyBody = "{\"apiKey\":\"" + secret + "\"}";
        String v1 = mvc.perform(post("/internal/api-keys/verify").header("X-Internal-Token", TOKEN)
                        .contentType(MediaType.APPLICATION_JSON).content(verifyBody))
                .andReturn().getResponse().getContentAsString();
        assertEquals(merchantId, mapper.readTree(v1).get("merchantId").asText());
        assertTrue(mapper.readTree(v1).get("valid").asBoolean());

        // revoke, then verify fails
        mvc.perform(delete("/v1/merchants/me/api-keys/" + keyId)
                        .header("X-Internal-Token", TOKEN).header("X-Merchant-Id", merchantId))
                .andExpect(status().isNoContent());
        String v2 = mvc.perform(post("/internal/api-keys/verify").header("X-Internal-Token", TOKEN)
                        .contentType(MediaType.APPLICATION_JSON).content(verifyBody))
                .andReturn().getResponse().getContentAsString();
        assertEquals(false, mapper.readTree(v2).get("valid").asBoolean());
    }

    @Test
    void directAccessWithoutInternalTokenIsRejected() throws Exception {
        mvc.perform(get("/v1/merchants/me")).andExpect(status().isUnauthorized());
    }

    @Test
    void invalidBodyReturnsProblemJson() throws Exception {
        mvc.perform(post("/v1/merchants").header("X-Internal-Token", TOKEN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"businessName\":\"\",\"email\":\"bad\",\"country\":\"LKA\"}"))
                .andExpect(status().isBadRequest());
    }
}