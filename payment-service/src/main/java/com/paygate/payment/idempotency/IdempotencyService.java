package com.paygate.payment.idempotency;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.paygate.payment.config.IdempotencyProperties;
import com.paygate.payment.error.ApiException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.UUID;
import java.util.function.Supplier;
import java.util.regex.Pattern;

/**
 * Same Idempotency-Key + same request  -> replay the stored response.
 * Same key + different request          -> 422.
 * Same key while first is running       -> 409.
 */
@Service
public class IdempotencyService {

    public record Result<T>(int status, T body, boolean replayed) {}

    private record Stored(String state, String fingerprint, int status, String body) {}

    private static final Logger log = LoggerFactory.getLogger(IdempotencyService.class);
    private static final Pattern KEY_FORMAT = Pattern.compile("^[A-Za-z0-9_\\-:.]{8,128}$");

    private final StringRedisTemplate redis;
    private final ObjectMapper mapper;
    private final IdempotencyProperties props;

    public IdempotencyService(StringRedisTemplate redis, ObjectMapper mapper, IdempotencyProperties props) {
        this.redis = redis;
        this.mapper = mapper;
        this.props = props;
    }

    public String requireKey(String key) {
        if (key == null || !KEY_FORMAT.matcher(key).matches()) {
            throw ApiException.badRequest("invalid_idempotency_key",
                    "Send an Idempotency-Key header of 8-128 characters (letters, digits, _ - : .).");
        }
        return key;
    }

    /** Operations whose key is optional (capture, void): null or blank means "not idempotent-tracked". */
    public String optionalKey(String key) {
        return (key == null || key.isBlank()) ? null : requireKey(key);
    }

    public String fingerprint(String operation, Object payload) {
        try {
            String raw = operation + "|" + mapper.writeValueAsString(payload);
            byte[] hash = MessageDigest.getInstance("SHA-256").digest(raw.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (Exception e) {
            throw new IllegalStateException("Cannot fingerprint request", e);
        }
    }

    public <T> Result<T> execute(UUID merchantId, String key, String fingerprint, int status,
                                 Class<T> type, Supplier<T> action) {
        if (key == null) {
            return new Result<>(status, action.get(), false);
        }
        String redisKey = "idem:" + merchantId + ":" + key;

        for (int attempt = 0; attempt < 2; attempt++) {
            Boolean acquired = redis.opsForValue().setIfAbsent(
                    redisKey, write(new Stored("IN_PROGRESS", fingerprint, 0, null)), props.lockTtl());
            if (Boolean.TRUE.equals(acquired)) {
                return runAndStore(redisKey, fingerprint, status, action);
            }
            String raw = redis.opsForValue().get(redisKey);
            if (raw == null) {
                continue; // expired between the two calls, try again
            }
            Stored stored = read(raw, Stored.class);
            if (!stored.fingerprint().equals(fingerprint)) {
                throw ApiException.unprocessable("idempotency_key_reuse",
                        "This Idempotency-Key was already used with a different request.");
            }
            if ("IN_PROGRESS".equals(stored.state())) {
                throw ApiException.conflict("request_in_progress",
                        "A request with this Idempotency-Key is still being processed.");
            }
            return new Result<>(stored.status(), read(stored.body(), type), true);
        }
        throw ApiException.conflict("request_in_progress", "Please retry the request.");
    }

    private <T> Result<T> runAndStore(String redisKey, String fingerprint, int status, Supplier<T> action) {
        T body;
        try {
            body = action.get();   // the service call has committed its DB transaction when it returns
        } catch (RuntimeException e) {
            redis.delete(redisKey);   // nothing was committed, so let the client retry with the same key
            throw e;
        }
        try {
            redis.opsForValue().set(redisKey,
                    write(new Stored("DONE", fingerprint, status, write(body))), props.ttl());
        } catch (RuntimeException e) {
            // Payment is committed. If the lock key lingers, a retry gets 409; the DB unique constraint stops duplicates.
            log.warn("Could not store idempotent response for {}", redisKey, e);
        }
        return new Result<>(status, body, false);
    }

    private String write(Object value) {
        try {
            return mapper.writeValueAsString(value);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }

    private <T> T read(String json, Class<T> type) {
        try {
            return mapper.readValue(json, type);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }
}