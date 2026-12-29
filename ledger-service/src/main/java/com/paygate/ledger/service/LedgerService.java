package com.paygate.ledger.service;

import com.paygate.common.contract.LedgerPostRequest;
import com.paygate.ledger.config.LedgerProperties;
import com.paygate.ledger.domain.*;
import com.paygate.ledger.error.ApiException;
import com.paygate.ledger.repository.AccountRepository;
import com.paygate.ledger.repository.JournalEntryRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class LedgerService {

    /** Owner of platform-wide accounts (receivable, fee revenue). */
    private static final UUID PLATFORM = new UUID(0L, 0L);

    private final AccountRepository accounts;
    private final JournalEntryRepository entries;
    private final LedgerProperties props;
    private final TransactionTemplate tx;

    /** Idempotent by reference: posting the same reference twice returns the first entry. */
    public JournalEntry post(LedgerPostRequest request) {
        validate(request);
        try {
            return tx.execute(status -> postInTx(request));
        } catch (DataIntegrityViolationException e) {
            // lost a race against an identical request: the entry exists now
            return tx.execute(status -> entries.findByReference(request.reference()).orElseThrow(() -> e));
        }
    }

    private JournalEntry postInTx(LedgerPostRequest r) {
        Optional<JournalEntry> existing = entries.findByReference(r.reference());
        if (existing.isPresent()) {
            return existing.get();
        }
        EntryType type = EntryType.valueOf(r.type());
        List<PostingRules.Line> lines = type == EntryType.CAPTURE
                ? PostingRules.capture(r.amount(), PostingRules.fee(r.amount(), props.feeBps(), props.fixedFee()))
                : PostingRules.refund(r.amount());

        String description = (type == EntryType.CAPTURE ? "Capture of payment " : "Refund of payment ") + r.paymentId();
        JournalEntry entry = JournalEntry.create(r.reference(), type, r.merchantId(), r.paymentId(),
                r.refundId(), r.currency(), description);
        for (PostingRules.Line line : lines) {
            UUID owner = line.merchantScoped() ? r.merchantId() : PLATFORM;
            Account account = account(line.accountCode(), line.type(), owner, r.currency());
            entry.addLine(account.getId(), line.direction(), line.amount());
        }
        return entries.save(entry);
    }

    private Account account(String code, AccountType type, UUID owner, String currency) {
        accounts.insertIfAbsent(UUID.randomUUID(), code, type.name(), owner, currency);
        return accounts.findByCodeAndMerchantIdAndCurrency(code, owner, currency).orElseThrow();
    }

    private void validate(LedgerPostRequest r) {
        if (r.reference() == null || r.reference().isBlank() || r.reference().length() > 100) {
            throw ApiException.badRequest("invalid_request", "reference is required (max 100 characters).");
        }
        if (!"CAPTURE".equals(r.type()) && !"REFUND".equals(r.type())) {
            throw ApiException.badRequest("invalid_request", "type must be CAPTURE or REFUND.");
        }
        if (r.merchantId() == null || r.paymentId() == null) {
            throw ApiException.badRequest("invalid_request", "merchantId and paymentId are required.");
        }
        if ("REFUND".equals(r.type()) && r.refundId() == null) {
            throw ApiException.badRequest("invalid_request", "refundId is required for refunds.");
        }
        if (r.currency() == null || !r.currency().matches("[A-Z]{3}")) {
            throw ApiException.badRequest("invalid_request", "currency must be a 3-letter uppercase code.");
        }
        if (r.amount() <= 0) {
            throw ApiException.badRequest("invalid_request", "amount must be positive.");
        }
    }
}
