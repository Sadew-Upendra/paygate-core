package com.paygate.ledger.repository;

import com.paygate.ledger.domain.Account;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

public interface AccountRepository extends JpaRepository<Account, UUID> {

    Optional<Account> findByCodeAndMerchantIdAndCurrency(String code, UUID merchantId, String currency);

    @Modifying
    @Query(value = "INSERT INTO accounts (id, code, type, merchant_id, currency, created_at) "
            + "VALUES (:id, :code, :type, :merchantId, :currency, now()) "
            + "ON CONFLICT (code, merchant_id, currency) DO NOTHING", nativeQuery = true)
    int insertIfAbsent(@Param("id") UUID id, @Param("code") String code, @Param("type") String type,
                       @Param("merchantId") UUID merchantId, @Param("currency") String currency);
}
