package com.paygate.payment.acquirer;

import com.paygate.common.ApiHeaders;
import com.paygate.common.contract.AuthorizeRequest;
import com.paygate.common.contract.AuthorizeResponse;
import com.paygate.common.contract.CaptureRequest;
import com.paygate.common.contract.VoidRequest;
import com.paygate.common.contract.RefundRequest;
import com.paygate.payment.config.AcquirerProperties;
import com.paygate.payment.config.SecurityProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.util.UUID;

/**
 * Talks to the acquirer-simulator. Authorize is never retried (a blind retry could authorize twice).
 * Capture and void are safe to repeat, so they retry with a short backoff.
 */
@Component
@ConditionalOnProperty(name = "paygate.acquirer.mode", havingValue = "http", matchIfMissing = true)
public class HttpAcquirerClient implements AcquirerClient {

    private static final Logger log = LoggerFactory.getLogger(HttpAcquirerClient.class);
    private static final int MAX_ATTEMPTS = 3;

    private final RestClient client;

    public HttpAcquirerClient(AcquirerProperties props, SecurityProperties security) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout((int) props.connectTimeout().toMillis());
        factory.setReadTimeout((int) props.readTimeout().toMillis());
        this.client = RestClient.builder()
                .baseUrl(props.baseUrl())
                .requestFactory(factory)
                .defaultHeader(ApiHeaders.INTERNAL_TOKEN, security.internalToken())
                .build();
    }

    @Override
    public AcquirerResult authorize(UUID merchantId, String paymentMethod, long amount, String currency) {
        try {
            AuthorizeResponse r = client.post().uri("/internal/acquirer/authorize")
                    .body(new AuthorizeRequest(paymentMethod, merchantId, amount, currency))
                    .retrieve()
                    .body(AuthorizeResponse.class);
            if (r == null) {
                throw new AcquirerUnavailableException("Empty response from acquirer");
            }
            return r.approved()
                    ? AcquirerResult.approved(r.reference())
                    : AcquirerResult.declined(r.declineCode(), r.declineMessage());
        } catch (RestClientException e) {
            throw new AcquirerUnavailableException("Acquirer authorize failed: " + e.getMessage());
        }
    }

    @Override
    public void capture(String acquirerReference, long amount) {
        withRetry("capture", () -> client.post().uri("/internal/acquirer/capture")
                .body(new CaptureRequest(acquirerReference, amount))
                .retrieve().toBodilessEntity());
    }

    @Override
    public void voidAuthorization(String acquirerReference) {
        withRetry("void", () -> client.post().uri("/internal/acquirer/void")
                .body(new VoidRequest(acquirerReference))
                .retrieve().toBodilessEntity());
    }

    @Override
    public void refund(String acquirerReference, long amount, String refundId) {
        withRetry("refund", () -> client.post().uri("/internal/acquirer/refund")
                .body(new RefundRequest(acquirerReference, amount, refundId))
                .retrieve().toBodilessEntity());
    }

    private void withRetry(String operation, Runnable call) {
        RestClientException last = null;
        for (int attempt = 1; attempt <= MAX_ATTEMPTS; attempt++) {
            try {
                call.run();
                return;
            } catch (RestClientException e) {
                last = e;
                log.warn("Acquirer {} attempt {}/{} failed: {}", operation, attempt, MAX_ATTEMPTS, e.getMessage());
                if (attempt < MAX_ATTEMPTS) {
                    try {
                        Thread.sleep(200L * attempt);
                    } catch (InterruptedException ie) {
                        Thread.currentThread().interrupt();
                        break;
                    }
                }
            }
        }
        throw new AcquirerUnavailableException("Acquirer " + operation + " failed: " + (last == null ? "" : last.getMessage()));
    }
}