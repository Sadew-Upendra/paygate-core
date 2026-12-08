package com.paygate.merchant;

import com.paygate.merchant.config.SecurityProperties;
import com.paygate.merchant.domain.ApiKeyMode;
import com.paygate.merchant.security.ApiKeyCodec;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ApiKeyCodecTest {

    private final ApiKeyCodec codec = new ApiKeyCodec(
            new SecurityProperties("t", "unit-test-pepper-unit-test-pepper-1234"));

    @Test
    void generatedKeyHasExpectedShapeAndVerifies() {
        ApiKeyCodec.GeneratedKey g = codec.generate(ApiKeyMode.TEST);
        assertTrue(g.fullKey().startsWith("sk_test_"));
        assertEquals(g.prefix(), codec.extractPrefix(g.fullKey()).orElseThrow());
        assertTrue(codec.matches(g.fullKey(), g.hash()));
        assertFalse(codec.matches(g.fullKey() + "x", g.hash()));
    }

    @Test
    void malformedKeysAreRejected() {
        assertTrue(codec.extractPrefix("nonsense").isEmpty());
        assertTrue(codec.extractPrefix(null).isEmpty());
    }

    @Test
    void shortPepperFailsFast() {
        assertThrows(IllegalStateException.class,
                () -> new ApiKeyCodec(new SecurityProperties("t", "short")));
    }
}