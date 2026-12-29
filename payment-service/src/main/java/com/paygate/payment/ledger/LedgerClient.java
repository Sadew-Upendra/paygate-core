package com.paygate.payment.ledger;

import com.paygate.common.ApiHeaders;
import com.paygate.common.contract.LedgerPostRequest;
import com.paygate.payment.config.LedgerClientProperties;
import com.paygate.payment.config.SecurityProperties;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

@Component
public class LedgerClient {

    private final RestClient client;

    public LedgerClient(LedgerClientProperties props, SecurityProperties security) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(1000);
        factory.setReadTimeout(3000);
        this.client = RestClient.builder()
                .baseUrl(props.baseUrl())
                .requestFactory(factory)
                .defaultHeader(ApiHeaders.INTERNAL_TOKEN, security.internalToken())
                .build();
    }

    /** Throws a RestClientException on any failure; the outbox publisher retries. */
    public void post(LedgerPostRequest request) {
        client.post().uri("/internal/ledger/post").body(request).retrieve().toBodilessEntity();
    }
}
