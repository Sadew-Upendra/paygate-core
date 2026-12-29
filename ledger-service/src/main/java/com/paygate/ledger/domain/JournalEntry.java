package com.paygate.ledger.domain;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "journal_entries")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class JournalEntry {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false, updatable = false)
    private String reference;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false)
    private EntryType type;

    @Column(name = "merchant_id", nullable = false, updatable = false)
    private UUID merchantId;

    @Column(name = "payment_id", nullable = false, updatable = false)
    private UUID paymentId;

    @Column(name = "refund_id", updatable = false)
    private UUID refundId;

    @Column(nullable = false, updatable = false, length = 3)
    private String currency;

    @Column(updatable = false)
    private String description;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @OneToMany(mappedBy = "entry", cascade = CascadeType.ALL)
    private List<JournalLine> lines = new ArrayList<>();

    public static JournalEntry create(String reference, EntryType type, UUID merchantId, UUID paymentId,
                                      UUID refundId, String currency, String description) {
        JournalEntry e = new JournalEntry();
        e.reference = reference;
        e.type = type;
        e.merchantId = merchantId;
        e.paymentId = paymentId;
        e.refundId = refundId;
        e.currency = currency;
        e.description = description;
        e.createdAt = Instant.now();
        return e;
    }

    public void addLine(UUID accountId, Direction direction, long amount) {
        lines.add(JournalLine.of(this, accountId, direction, amount));
    }
}
