package com.paygate.vault.repository;

import com.paygate.vault.domain.StoredCard;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface CardRepository extends JpaRepository<StoredCard, String> {

    Optional<StoredCard> findByIdAndMerchantId(String id, UUID merchantId);

    long deleteByIdAndMerchantId(String id, UUID merchantId);
}