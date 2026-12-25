package com.paygate.vault.crypto;

import com.paygate.vault.config.VaultProperties;
import org.springframework.stereotype.Component;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;

/**
 * Envelope encryption: a fresh random data key (DEK) encrypts the value, and the master key (KEK)
 * wraps the DEK. Both use AES-256-GCM with the same associated data, so ciphertext can't be
 * moved to another token or merchant.
 */
@Component
public class EnvelopeCipher {

    public record Sealed(String ciphertext, String iv, String wrappedDek, String dekIv, int keyVersion) {}

    private static final int IV_BYTES = 12;
    private static final int TAG_BITS = 128;

    private final SecureRandom random = new SecureRandom();
    private final byte[] kek;
    private final int keyVersion;

    public EnvelopeCipher(VaultProperties props) {
        byte[] decoded;
        try {
            decoded = Base64.getDecoder().decode(props.masterKey());
        } catch (IllegalArgumentException | NullPointerException e) {
            throw new IllegalStateException("VAULT_MASTER_KEY must be a base64 string", e);
        }
        if (decoded.length != 32) {
            throw new IllegalStateException("VAULT_MASTER_KEY must decode to 32 bytes (openssl rand -base64 32)");
        }
        this.kek = decoded;
        this.keyVersion = props.keyVersion();
    }

    public Sealed seal(String plaintext, String aad) {
        byte[] dek = randomBytes(32);
        try {
            byte[] aadBytes = aad.getBytes(StandardCharsets.UTF_8);
            byte[] iv = randomBytes(IV_BYTES);
            byte[] dekIv = randomBytes(IV_BYTES);
            byte[] ciphertext = gcm(Cipher.ENCRYPT_MODE, dek, iv, aadBytes, plaintext.getBytes(StandardCharsets.UTF_8));
            byte[] wrapped = gcm(Cipher.ENCRYPT_MODE, kek, dekIv, aadBytes, dek);
            return new Sealed(b64(ciphertext), b64(iv), b64(wrapped), b64(dekIv), keyVersion);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Encryption failed", e);
        } finally {
            Arrays.fill(dek, (byte) 0);
        }
    }

    public String open(Sealed sealed, String aad) {
        if (sealed.keyVersion() != keyVersion) {
            throw new IllegalStateException("Unknown master key version " + sealed.keyVersion());
        }
        byte[] dek = null;
        try {
            byte[] aadBytes = aad.getBytes(StandardCharsets.UTF_8);
            dek = gcm(Cipher.DECRYPT_MODE, kek, unb64(sealed.dekIv()), aadBytes, unb64(sealed.wrappedDek()));
            byte[] plain = gcm(Cipher.DECRYPT_MODE, dek, unb64(sealed.iv()), aadBytes, unb64(sealed.ciphertext()));
            return new String(plain, StandardCharsets.UTF_8);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Decryption failed (tampered data or wrong key)", e);
        } finally {
            if (dek != null) {
                Arrays.fill(dek, (byte) 0);
            }
        }
    }

    private byte[] gcm(int mode, byte[] key, byte[] iv, byte[] aad, byte[] input) throws GeneralSecurityException {
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(mode, new SecretKeySpec(key, "AES"), new GCMParameterSpec(TAG_BITS, iv));
        cipher.updateAAD(aad);
        return cipher.doFinal(input);
    }

    private byte[] randomBytes(int n) {
        byte[] bytes = new byte[n];
        random.nextBytes(bytes);
        return bytes;
    }

    private static String b64(byte[] bytes) {
        return Base64.getEncoder().encodeToString(bytes);
    }

    private static byte[] unb64(String s) {
        return Base64.getDecoder().decode(s);
    }
}