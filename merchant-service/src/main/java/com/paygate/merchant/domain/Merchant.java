package com.paygate.merchant.domain;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "merchants")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Merchant {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "business_name", nullable = false)
    private String businessName;

    @Column(nullable = false, unique = true)
    private String email;

    @Column(nullable = false, length = 2)
    private String country;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private MerchantStatus status;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public static Merchant create(String businessName, String email, String country) {
        Merchant m = new Merchant();
        Instant now = Instant.now();
        m.businessName = businessName.trim();
        m.email = email.trim().toLowerCase();
        m.country = country.toUpperCase();
        m.status = MerchantStatus.ACTIVE;
        m.createdAt = now;
        m.updatedAt = now;
        return m;
    }

    public boolean isActive() {
        return status == MerchantStatus.ACTIVE;
    }
}