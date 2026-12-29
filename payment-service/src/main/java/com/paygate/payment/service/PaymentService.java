package com.paygate.payment.service;

import com.paygate.payment.acquirer.AcquirerClient;
import com.paygate.payment.acquirer.AcquirerResult;
import com.paygate.payment.acquirer.AcquirerUnavailableException;
import com.paygate.payment.domain.*;
import com.paygate.payment.error.ApiException;
import com.paygate.payment.outbox.OutboxService;
import com.paygate.payment.repository.PaymentEventRepository;
import com.paygate.payment.repository.PaymentRepository;
import com.paygate.payment.web.dto.Dtos.CreatePaymentRequest;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * The acquirer is never called while a database transaction is open:
 * short transaction -> network call -> short transaction.
 */
@Service
@RequiredArgsConstructor
public class PaymentService {

    private enum Op { CAPTURE, VOID }

    private static final Logger log = LoggerFactory.getLogger(PaymentService.class);
    private static final Set<String> CURRENCIES = Set.of("USD", "EUR", "GBP", "LKR");

    private final PaymentRepository payments;
    private final PaymentEventRepository events;
    private final AcquirerClient acquirer;
    private final TransactionTemplate tx;
    private final OutboxService outbox;

    public Payment create(UUID merchantId, String idempotencyKey, CreatePaymentRequest req) {
        String currency = req.currency().toUpperCase();
        if (!CURRENCIES.contains(currency)) {
            throw ApiException.badRequest("unsupported_currency", "Supported currencies: EUR, GBP, LKR, USD");
        }
        CaptureMethod method = req.captureMethod() == null ? CaptureMethod.AUTOMATIC : req.captureMethod();

        // 1) persist the payment intent
        UUID id = tx.execute(status -> {
            Payment p = payments.save(Payment.create(merchantId, req.amount(), currency, method,
                    req.paymentMethod(), req.description(), idempotencyKey));
            record(p, null, "payment created");
            return p.getId();
        });

        // 2) ask the acquirer, with no database transaction open
        AcquirerResult result = null;
        boolean unavailable = false;
        try {
            result = acquirer.authorize(merchantId, req.paymentMethod(), req.amount(), currency);
        } catch (AcquirerUnavailableException e) {
            unavailable = true;
            log.warn("Authorize failed for payment {}: {}", id, e.getMessage());
        }

        // 3) record the outcome
        final AcquirerResult outcome = result;
        final boolean down = unavailable;
        tx.executeWithoutResult(status -> {
            Payment p = lock(merchantId, id);
            PaymentStatus from = p.getStatus();
            if (down) {
                p.fail("acquirer_unavailable", "The payment network did not respond.");
                record(p, from, "failed: acquirer unavailable");
            } else if (outcome.approved()) {
                p.authorize(outcome.reference());
                record(p, from, "authorized");
            } else {
                p.decline(outcome.declineCode(), outcome.declineMessage());
                record(p, from, "declined: " + outcome.declineCode());
            }
        });

        if (!down && outcome.approved() && method == CaptureMethod.AUTOMATIC) {
            try {
                capture(merchantId, id);
            } catch (AcquirerUnavailableException e) {
                log.warn("Auto-capture failed for payment {}; it stays AUTHORIZED", id);
            }
        }
        return payments.findByIdAndMerchantId(id, merchantId).orElseThrow();
    }

    public Payment capture(UUID merchantId, UUID id) {
        return twoPhase(merchantId, id, Op.CAPTURE);
    }

    public Payment voidPayment(UUID merchantId, UUID id) {
        return twoPhase(merchantId, id, Op.VOID);
    }

    @Transactional(readOnly = true)
    public Payment get(UUID merchantId, UUID id) {
        return payments.findByIdAndMerchantId(id, merchantId)
                .orElseThrow(() -> ApiException.notFound("Payment not found."));
    }

    @Transactional(readOnly = true)
    public Page<Payment> list(UUID merchantId, int page, int size) {
        int safeSize = Math.min(Math.max(size, 1), 100);
        return payments.findByMerchantIdOrderByCreatedAtDesc(merchantId, PageRequest.of(Math.max(page, 0), safeSize));
    }

    @Transactional(readOnly = true)
    public List<PaymentEvent> events(UUID merchantId, UUID id) {
        Payment p = get(merchantId, id);
        return events.findByPaymentIdOrderByCreatedAtAsc(p.getId());
    }

    /** AUTHORIZED -> (CAPTURING|VOIDING) -> acquirer call -> (CAPTURED|VOIDED), or back to AUTHORIZED on failure. */
    private Payment twoPhase(UUID merchantId, UUID id, Op op) {
        PaymentStatus busy = op == Op.CAPTURE ? PaymentStatus.CAPTURING : PaymentStatus.VOIDING;
        PaymentStatus done = op == Op.CAPTURE ? PaymentStatus.CAPTURED : PaymentStatus.VOIDED;
        String verb = op == Op.CAPTURE ? "captured" : "voided";

        // phase 1: claim the payment (row lock, short transaction)
        Payment started = tx.execute(status -> {
            Payment p = lock(merchantId, id);
            if (p.getStatus() == done) {
                return p;   // naturally idempotent
            }
            if (p.getStatus() == busy) {
                throw ApiException.conflict("operation_in_progress",
                        "This payment is already being " + verb + ".");
            }
            if (p.getStatus() != PaymentStatus.AUTHORIZED) {
                throw ApiException.conflict("invalid_state", "Only AUTHORIZED payments can be " + verb + ".");
            }
            PaymentStatus from = p.getStatus();
            p.moveTo(busy);
            record(p, from, op.name().toLowerCase() + " started");
            return p;
        });
        if (started.getStatus() == done) {
            return started;
        }

        // acquirer call, no transaction open
        try {
            if (op == Op.CAPTURE) {
                acquirer.capture(started.getAcquirerReference(), started.getAmount());
            } else {
                acquirer.voidAuthorization(started.getAcquirerReference());
            }
        } catch (AcquirerUnavailableException e) {
            tx.executeWithoutResult(status -> {
                Payment p = lock(merchantId, id);
                PaymentStatus from = p.getStatus();
                p.moveTo(PaymentStatus.AUTHORIZED);
                record(p, from, op.name().toLowerCase() + " failed, reverted: acquirer unavailable");
            });
            throw e;
        }

        // phase 2: finish
        return tx.execute(status -> {
            Payment p = lock(merchantId, id);
            PaymentStatus from = p.getStatus();
            p.moveTo(done);
            record(p, from, verb);
            if (op == Op.CAPTURE) {
                outbox.enqueueCapture(p);
            }
            return p;
        });
    }

    private Payment lock(UUID merchantId, UUID id) {
        return payments.findForUpdate(id, merchantId)
                .orElseThrow(() -> ApiException.notFound("Payment not found."));
    }

    private void record(Payment p, PaymentStatus from, String reason) {
        events.save(PaymentEvent.of(p.getId(), from, p.getStatus(), reason));
    }
}