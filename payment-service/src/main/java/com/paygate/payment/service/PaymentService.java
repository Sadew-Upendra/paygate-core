package com.paygate.payment.service;

import com.paygate.payment.acquirer.AcquirerClient;
import com.paygate.payment.acquirer.AcquirerResult;
import com.paygate.payment.acquirer.AcquirerUnavailableException;
import com.paygate.payment.domain.*;
import com.paygate.payment.error.ApiException;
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

import java.util.List;
import java.util.Set;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class PaymentService {

    private static final Logger log = LoggerFactory.getLogger(PaymentService.class);
    private static final Set<String> CURRENCIES = Set.of("USD", "EUR", "GBP", "LKR");

    private final PaymentRepository payments;
    private final PaymentEventRepository events;
    private final AcquirerClient acquirer;

    /** Create + authorize (+ capture when captureMethod is AUTOMATIC) in one transaction. */
    @Transactional
    public Payment create(UUID merchantId, String idempotencyKey, CreatePaymentRequest req) {
        String currency = req.currency().toUpperCase();
        if (!CURRENCIES.contains(currency)) {
            throw ApiException.badRequest("unsupported_currency",
                    "Supported currencies: " + String.join(", ", new java.util.TreeSet<>(CURRENCIES)));
        }
        CaptureMethod method = req.captureMethod() == null ? CaptureMethod.AUTOMATIC : req.captureMethod();

        Payment p = payments.save(Payment.create(merchantId, req.amount(), currency, method,
                req.paymentMethod(), req.description(), idempotencyKey));
        record(p, null, "payment created");

        try {
            AcquirerResult result = acquirer.authorize(p.getPaymentMethod(), p.getAmount(), currency);
            PaymentStatus from = p.getStatus();
            if (result.approved()) {
                p.authorize(result.reference());
                record(p, from, "authorized");
                if (method == CaptureMethod.AUTOMATIC) {
                    autoCapture(p);
                }
            } else {
                p.decline(result.declineCode(), result.declineMessage());
                record(p, from, "declined: " + result.declineCode());
            }
        } catch (AcquirerUnavailableException e) {
            PaymentStatus from = p.getStatus();
            p.fail("acquirer_unavailable", "The payment network did not respond.");
            record(p, from, "failed: acquirer unavailable");
        }
        return p;
    }

    @Transactional
    public Payment capture(UUID merchantId, UUID id) {
        Payment p = lock(merchantId, id);
        if (p.getStatus() == PaymentStatus.CAPTURED) {
            return p;   // naturally idempotent
        }
        if (p.getStatus() != PaymentStatus.AUTHORIZED) {
            throw ApiException.conflict("invalid_state", "Only AUTHORIZED payments can be captured.");
        }
        acquirer.capture(p.getAcquirerReference(), p.getAmount());
        PaymentStatus from = p.getStatus();
        p.capture();
        record(p, from, "captured");
        return p;
    }

    @Transactional
    public Payment voidPayment(UUID merchantId, UUID id) {
        Payment p = lock(merchantId, id);
        if (p.getStatus() == PaymentStatus.VOIDED) {
            return p;
        }
        if (p.getStatus() != PaymentStatus.AUTHORIZED) {
            throw ApiException.conflict("invalid_state", "Only AUTHORIZED payments can be voided.");
        }
        acquirer.voidAuthorization(p.getAcquirerReference());
        PaymentStatus from = p.getStatus();
        p.voidAuthorization();
        record(p, from, "voided");
        return p;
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

    private void autoCapture(Payment p) {
        try {
            acquirer.capture(p.getAcquirerReference(), p.getAmount());
            PaymentStatus from = p.getStatus();
            p.capture();
            record(p, from, "auto-captured");
        } catch (AcquirerUnavailableException e) {
            log.warn("Auto-capture failed for payment {}", p.getId());
            record(p, p.getStatus(), "auto-capture failed, capture manually");
        }
    }

    private Payment lock(UUID merchantId, UUID id) {
        return payments.findForUpdate(id, merchantId)
                .orElseThrow(() -> ApiException.notFound("Payment not found."));
    }

    private void record(Payment p, PaymentStatus from, String reason) {
        events.save(PaymentEvent.of(p.getId(), from, p.getStatus(), reason));
    }
}