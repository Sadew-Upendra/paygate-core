package com.paygate.payment.outbox;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.paygate.common.contract.LedgerPostRequest;
import com.paygate.payment.domain.OutboxEvent;
import com.paygate.payment.domain.Payment;
import com.paygate.payment.domain.Refund;
import com.paygate.payment.repository.OutboxEventRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/** Call inside the same transaction that changes the payment, so state change and event commit together. */
@Service
@RequiredArgsConstructor
public class OutboxService {

    private final OutboxEventRepository repository;
    private final ObjectMapper mapper;

    public void enqueueCapture(Payment p) {
        enqueue(p, "LEDGER_CAPTURE", new LedgerPostRequest("capture:" + p.getId(), "CAPTURE",
                p.getMerchantId(), p.getId(), null, p.getCurrency(), p.getAmount()));
    }

    public void enqueueRefund(Payment p, Refund r) {
        enqueue(p, "LEDGER_REFUND", new LedgerPostRequest("refund:" + r.getId(), "REFUND",
                p.getMerchantId(), p.getId(), r.getId(), r.getCurrency(), r.getAmount()));
    }

    private void enqueue(Payment p, String type, LedgerPostRequest request) {
        try {
            repository.save(OutboxEvent.pending(p.getId(), type, mapper.writeValueAsString(request)));
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Cannot serialize outbox payload", e);
        }
    }
}
