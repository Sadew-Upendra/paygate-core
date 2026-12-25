package com.paygate.vault.domain;

import com.paygate.vault.crypto.EnvelopeCipher;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "cards")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class StoredCard {

    @Id
    private String id;

    @Column(name = "merchant_id", nullable = false, updatable = false)
    private UUID merchantId;

    @Column(nullable = false, updatable = false)
    private String brand;

    @Column(nullable = false, updatable = false, length = 4)
    private String last4;

    @Column(name = "exp_month", nullable = false, updatable = false)
    private int expMonth;

    @Column(name = "exp_year", nullable = false, updatable = false)
    private int expYear;

    @Column(nullable = false, updatable = false)
    private String fingerprint;

    @Column(name = "pan_ciphertext", nullable = false, updatable = false)
    private String panCiphertext;

    @Column(name = "pan_iv", nullable = false, updatable = false)
    private String panIv;

    @Column(name = "wrapped_dek", nullable = false, updatable = false)
    private String wrappedDek;

    @Column(name = "dek_iv", nullable = false, updatable = false)
    private String dekIv;

    @Column(name = "key_version", nullable = false, updatable = false)
    private int keyVersion;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    public static StoredCard create(String id, UUID merchantId, String brand, String last4, int expMonth,
                                    int expYear, String fingerprint, EnvelopeCipher.Sealed sealed) {
        StoredCard c = new StoredCard();
        c.id = id;
        c.merchantId = merchantId;
        c.brand = brand;
        c.last4 = last4;
        c.expMonth = expMonth;
        c.expYear = expYear;
        c.fingerprint = fingerprint;
        c.panCiphertext = sealed.ciphertext();
        c.panIv = sealed.iv();
        c.wrappedDek = sealed.wrappedDek();
        c.dekIv = sealed.dekIv();
        c.keyVersion = sealed.keyVersion();
        c.createdAt = Instant.now();
        return c;
    }

    public EnvelopeCipher.Sealed toSealed() {
        return new EnvelopeCipher.Sealed(panCiphertext, panIv, wrappedDek, dekIv, keyVersion);
    }
}