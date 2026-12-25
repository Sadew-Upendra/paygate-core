package com.paygate.vault;

import com.paygate.vault.config.VaultProperties;
import com.paygate.vault.crypto.EnvelopeCipher;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class EnvelopeCipherTest {

    private static final String KEY = "ZGV2LW9ubHktbWFzdGVyLWtleS0zMi1ieXRlcyEhISE=";

    private final EnvelopeCipher cipher =
            new EnvelopeCipher(new VaultProperties(KEY, 1, "f".repeat(32), List.of()));

    @Test
    void roundTrip() {
        EnvelopeCipher.Sealed sealed = cipher.seal("4242424242424242", "m1:tok_a");
        assertEquals("4242424242424242", cipher.open(sealed, "m1:tok_a"));
    }

    @Test
    void sameInputGivesDifferentCiphertext() {
        assertNotEquals(cipher.seal("4242424242424242", "x").ciphertext(),
                cipher.seal("4242424242424242", "x").ciphertext());
    }

    @Test
    void wrongAssociatedDataFails() {
        EnvelopeCipher.Sealed sealed = cipher.seal("4242424242424242", "m1:tok_a");
        assertThrows(IllegalStateException.class, () -> cipher.open(sealed, "m2:tok_a"));
    }

    @Test
    void badMasterKeyFailsFast() {
        assertThrows(IllegalStateException.class,
                () -> new EnvelopeCipher(new VaultProperties("c2hvcnQ=", 1, "f".repeat(32), List.of())));
    }
}