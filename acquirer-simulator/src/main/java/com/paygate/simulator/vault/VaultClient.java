package com.paygate.simulator.vault;

import com.paygate.common.ApiHeaders;
import com.paygate.common.contract.DetokenizeRequest;
import com.paygate.common.contract.DetokenizeResponse;
import com.paygate.simulator.config.SecurityProperties;
import com.paygate.simulator.config.VaultProperties;
import com.paygate.simulator.error.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.util.UUID;

@Component
public class VaultClient {

    private final RestClient client;

    public VaultClient(VaultProperties vault, SecurityProperties security) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(2000);
        factory.setReadTimeout(5000);
        this.client = RestClient.builder()
                .baseUrl(vault.baseUrl())
                .requestFactory(factory)
                .defaultHeader(ApiHeaders.INTERNAL_TOKEN, security.internalToken())
                .build();
    }

    public DetokenizeResponse detokenize(String token, UUID merchantId) {
        try {
            DetokenizeResponse response = client.post().uri("/internal/tokens/detokenize")
                    .body(new DetokenizeRequest(token, merchantId))
                    .retrieve()
                    .body(DetokenizeResponse.class);
            if (response == null) {
                throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "vault_unavailable", "Empty vault response.");
            }
            return response;
        } catch (HttpClientErrorException.NotFound e) {
            throw new TokenNotFoundException();
        } catch (RestClientException e) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "vault_unavailable", "Token vault is unavailable.");
        }
    }
}