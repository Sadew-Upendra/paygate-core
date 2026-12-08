package com.paygate.gateway.filter;

import com.paygate.common.ApiHeaders;
import com.paygate.common.contract.VerifyKeyRequest;
import com.paygate.common.contract.VerifyKeyResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.nio.charset.StandardCharsets;
import java.time.Duration;

@Component
public class ApiKeyAuthFilter implements GlobalFilter, Ordered {

    private enum Outcome { VALID, INVALID, UNAVAILABLE }

    private record Result(Outcome outcome, VerifyKeyResponse body) {}

    private final WebClient merchantClient;
    private final String internalToken;

    public ApiKeyAuthFilter(WebClient merchantServiceClient,
                            @Value("${paygate.security.internal-token}") String internalToken) {
        this.merchantClient = merchantServiceClient;
        this.internalToken = internalToken;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        ServerHttpRequest original = exchange.getRequest();

        // Never trust identity headers coming from the outside world.
        ServerHttpRequest base = original.mutate().headers(h -> {
            h.remove(ApiHeaders.MERCHANT_ID);
            h.remove(ApiHeaders.API_KEY_ID);
            h.remove(ApiHeaders.API_MODE);
            h.set(ApiHeaders.INTERNAL_TOKEN, internalToken);
        }).build();

        if (isPublic(original)) {
            return chain.filter(exchange.mutate().request(base).build());
        }

        String rawKey = bearerToken(original);
        if (rawKey == null) {
            return reject(exchange, HttpStatus.UNAUTHORIZED, "missing_api_key",
                    "Provide your API key as: Authorization: Bearer sk_test_...");
        }

        return verify(rawKey).flatMap(result -> switch (result.outcome()) {
            case VALID -> {
                VerifyKeyResponse v = result.body();
                ServerHttpRequest authed = base.mutate().headers(h -> {
                    h.set(ApiHeaders.MERCHANT_ID, v.merchantId().toString());
                    h.set(ApiHeaders.API_KEY_ID, v.keyId().toString());
                    h.set(ApiHeaders.API_MODE, v.mode());
                }).build();
                yield chain.filter(exchange.mutate().request(authed).build());
            }
            case INVALID -> reject(exchange, HttpStatus.UNAUTHORIZED, "invalid_api_key",
                    "The API key is invalid or has been revoked.");
            case UNAVAILABLE -> reject(exchange, HttpStatus.SERVICE_UNAVAILABLE, "auth_unavailable",
                    "Authentication is temporarily unavailable. Retry shortly.");
        });
    }

    private Mono<Result> verify(String rawKey) {
        return merchantClient.post().uri("/internal/api-keys/verify")
                .header(ApiHeaders.INTERNAL_TOKEN, internalToken)
                .bodyValue(new VerifyKeyRequest(rawKey))
                .retrieve()
                .bodyToMono(VerifyKeyResponse.class)
                .timeout(Duration.ofSeconds(3))
                .map(r -> new Result(r.valid() ? Outcome.VALID : Outcome.INVALID, r))
                .onErrorReturn(new Result(Outcome.UNAVAILABLE, null));
    }

    private boolean isPublic(ServerHttpRequest req) {
        String path = req.getPath().value();
        return req.getMethod() == HttpMethod.POST
                && (path.equals("/v1/merchants") || path.equals("/v1/merchants/"));
    }

    private String bearerToken(ServerHttpRequest req) {
        String header = req.getHeaders().getFirst("Authorization");
        if (header != null && header.regionMatches(true, 0, "Bearer ", 0, 7)) {
            String token = header.substring(7).trim();
            return token.isEmpty() ? null : token;
        }
        return null;
    }

    private Mono<Void> reject(ServerWebExchange exchange, HttpStatus status, String code, String detail) {
        var response = exchange.getResponse();
        response.setStatusCode(status);
        response.getHeaders().setContentType(MediaType.APPLICATION_PROBLEM_JSON);
        if (status == HttpStatus.UNAUTHORIZED) {
            response.getHeaders().set("WWW-Authenticate", "Bearer");
        }
        String requestId = response.getHeaders().getFirst(ApiHeaders.REQUEST_ID);
        String json = "{\"title\":\"" + status.getReasonPhrase() + "\",\"status\":" + status.value()
                + ",\"code\":\"" + code + "\",\"detail\":\"" + detail
                + "\",\"requestId\":\"" + requestId + "\"}";
        DataBuffer buffer = response.bufferFactory().wrap(json.getBytes(StandardCharsets.UTF_8));
        return response.writeWith(Mono.just(buffer));
    }

    @Override
    public int getOrder() {
        return -100;
    }
}