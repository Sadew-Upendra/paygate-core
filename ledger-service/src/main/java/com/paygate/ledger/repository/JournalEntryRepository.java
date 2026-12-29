package com.paygate.ledger.repository;

import com.paygate.ledger.domain.JournalEntry;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface JournalEntryRepository extends JpaRepository<JournalEntry, UUID> {

    Optional<JournalEntry> findByReference(String reference);

    Page<JournalEntry> findByMerchantIdOrderByCreatedAtDesc(UUID merchantId, Pageable pageable);
}