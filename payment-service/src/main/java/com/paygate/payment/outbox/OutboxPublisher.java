package com.paygate.payment.outbox;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.paygate.common.contract.LedgerPostRequest;
import com.paygate.payment.domain.OutboxEvent;
import com.paygate.payment.domain.OutboxStatus;
import com.paygate.payment.ledger.LedgerClient;
import com.paygate.payment.repository.OutboxEventRepository;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * claim (short tx, leases rows) -> HTTP call (no tx) -> mark result (short tx).
 * If we crash after the call but before marking, the lease expires and the event is re-sent;
 * the ledger is idempotent by reference, so that is safe.
 */
@Component
@ConditionalOnProperty(name = "paygate.outbox.enabled", havingValue = "true", matchIfMissing = true)
@RequiredArgsConstructor
public class OutboxPublisher {

    private static final Logger log = LoggerFactory.getLogger(OutboxPublisher.class);
    private static final int BATCH_SIZE = 20;
    private static final long LEASE_SECONDS = 60;

    private final OutboxEventRepository outbox;
    private final LedgerClient ledger;
    private final TransactionTemplate tx;
    private final ObjectMapper mapper;

    @Scheduled(fixedDelayString = "${paygate.outbox.poll-interval:1000}")
    public void poll() {
        List<UUID> ids = tx.execute(status -> {
            List<OutboxEvent> batch = outbox.claimBatch(BATCH_SIZE);
            Instant lease = Instant.now().plusSeconds(LEASE_SECONDS);
            batch.forEach(e -> e.lease(lease));
            return batch.stream().map(OutboxEvent::getId).toList();
        });
        if (ids == null) {
            return;
        }
        for (UUID id : ids) {
            deliver(id);
        }
    }

    private void deliver(UUID id) {
        OutboxEvent event = outbox.findById(id).orElse(null);
        if (event == null || event.getStatus() != OutboxStatus.PENDING) {
            return;
        }
        try {
            ledger.post(mapper.readValue(event.getPayload(), LedgerPostRequest.class));
            tx.executeWithoutResult(status -> outbox.findById(id).ifPresent(OutboxEvent::markSent));
        } catch (Exception e) {
            log.warn("Outbox event {} ({}) failed: {}", id, event.getType(), e.getMessage());
            tx.executeWithoutResult(status -> outbox.findById(id)
                    .ifPresent(ev -> ev.recordFailure(e.getMessage(), Instant.now())));
        }
    }
}
