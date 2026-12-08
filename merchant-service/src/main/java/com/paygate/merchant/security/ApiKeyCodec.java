package com.paygate.merchant.security;

import com.paygate.merchant.config.SecurityProperties;
import com.paygate.merchant.domain.ApiKeyMode;
import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.HexFormat;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Format: sk_{test|live}_{8 chars}_{32 chars}. Only the HMAC hash is stored. */
@Component
public class ApiKeyCodec {

    public record GeneratedKey(String fullKey, String prefix, String hash) {}

    private static final String ALPHABET =
            "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789";
    private static final Pattern FORMAT =
            Pattern.compile("^(sk_(?:test|live)_[A-Za-z0-9]{8})_[A-Za-z0-9]{32}$");

    private final SecureRandom random = new SecureRandom();
    private final byte[] pepper;

    public ApiKeyCodec(SecurityProperties props) {
        String p = props.apiKeyPepper();
        if (p == null || p.length() < 32) {
            throw new IllegalStateException("API_KEY_PEPPER must be at least 32 characters");
        }
        this.pepper = p.getBytes(StandardCharsets.UTF_8);
    }

    public GeneratedKey generate(ApiKeyMode mode) {
        String prefix = "sk_" + mode.name().toLowerCase() + "_" + randomString(8);
        String full = prefix + "_" + randomString(32);
        return new GeneratedKey(full, prefix, hash(full));
    }

    public Optional<String> extractPrefix(String rawKey) {
        if (rawKey == null) {
            return Optional.empty();
        }
        Matcher m = FORMAT.matcher(rawKey);
        return m.matches() ? Optional.of(m.group(1)) : Optional.empty();
    }

    public String hash(String rawKey) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(pepper, "HmacSHA256"));
            return HexFormat.of().formatHex(mac.doFinal(rawKey.getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("HMAC unavailable", e);
        }
    }

    public boolean matches(String rawKey, String storedHash) {
        return MessageDigest.isEqual(
                hash(rawKey).getBytes(StandardCharsets.UTF_8),
                storedHash.getBytes(StandardCharsets.UTF_8));
    }

    private String randomString(int length) {
        StringBuilder sb = new StringBuilder(length);
        for (int i = 0; i < length; i++) {
            sb.append(ALPHABET.charAt(random.nextInt(ALPHABET.length())));
        }
        return sb.toString();
    }
}