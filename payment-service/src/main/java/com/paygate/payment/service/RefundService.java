package com.paygate.payment.service;

import com.paygate.payment.acquirer.AcquirerClient;
import com.paygate.payment.acquirer.AcquirerUnavailableException;
import com.paygate.payment.domain.*;
import com.paygate.payment.error.ApiException;
import com.paygate.payment.outbox.OutboxService;
import com.paygate.payment.repository.PaymentEventRepository;
import com.paygate.payment.repository.PaymentRepository;
import com.paygate.payment.repository.RefundRepository;
import com.paygate.payment.web.dto.Dtos.CreateRefundRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.List;
import java.util.UUID;

/** reserve (row lock) -> acquirer call (no tx) -> complete. Reservations count against the refundable amount. */
@Service
@RequiredArgsConstructor
public class RefundService {

    private record Reserved(Refund refund, String acquirerReference) {}

    private static final List<RefundStatus> COUNTED = List.of(RefundStatus.PENDING, RefundStatus.SUCCEEDED);

    private final PaymentRepository payments;
    private final PaymentEventRepository events;
    private final RefundRepository refunds;
    private final AcquirerClient acquirer;
    private final OutboxService outbox;
    private final TransactionTemplate tx;

    public Refund create(UUID merchantId, UUID paymentId, String idempotencyKey, CreateRefundRequest req) {
        // phase 1: validate and reserve under the payment row lock
        Reserved reserved = tx.execute(status -> {
            Payment p = payments.findForUpdate(paymentId, merchantId)
                    .orElseThrow(() -> ApiException.notFound("Payment not found."));
            if (p.getStatus() != PaymentStatus.CAPTURED && p.getStatus() != PaymentStatus.PARTIALLY_REFUNDED) {
                throw ApiException.conflict("invalid_state", "Only captured payments can be refunded.");
            }
            long remaining = p.getAmount() - refunds.sumAmount(paymentId, COUNTED);
            long amount = req.amount() == null ? remaining : req.amount();
            if (amount <= 0) {
                throw ApiException.badRequest("nothing_to_refund", "This payment has nothing left to refund.");
            }
            if (amount > remaining) {
                throw ApiException.badRequest("refund_exceeds_remaining",
                        "Only " + remaining + " is left to refund on this payment.");
            }
            Refund refund = refunds.save(Refund.create(p, amount, req.reason(), idempotencyKey));
            return new Reserved(refund, p.getAcquirerReference());
        });

        UUID refundId = reserved.refund().getId();

        // acquirer call, no transaction open
        try {
            acquirer.refund(reserved.acquirerReference(), reserved.refund().getAmount(), refundId.toString());
        } catch (AcquirerUnavailableException e) {
            tx.executeWithoutResult(status ->
                    refunds.findById(refundId).ifPresent(r -> r.fail("The payment network was unavailable.")));
            throw e;   // reservation released: the failed refund no longer counts
        }

        // phase 2: complete (state change and ledger event commit together)
        return tx.execute(status -> {
            Payment p = payments.findForUpdate(paymentId, merchantId).orElseThrow();
            Refund refund = refunds.findById(refundId).orElseThrow();
            refund.succeed();
            long succeeded = refunds.sumAmount(paymentId, List.of(RefundStatus.SUCCEEDED));
            PaymentStatus from = p.getStatus();
            p.moveTo(succeeded >= p.getAmount() ? PaymentStatus.REFUNDED : PaymentStatus.PARTIALLY_REFUNDED);
            events.save(PaymentEvent.of(p.getId(), from, p.getStatus(), "refund of " + refund.getAmount() + " succeeded"));
            outbox.enqueueRefund(p, refund);
            return refund;
        });
    }

    @Transactional(readOnly = true)
    public List<Refund> list(UUID merchantId, UUID paymentId) {
        payments.findByIdAndMerchantId(paymentId, merchantId)
                .orElseThrow(() -> ApiException.notFound("Payment not found."));
        return refunds.findByPaymentIdOrderByCreatedAtAsc(paymentId);
    }
}
