package com.paygate.payment.acquirer;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.UUID;

/** Phase 2 stand-in. Phase 3 replaces it with an HTTP client for the acquirer-simulator service. */
@Component
@ConditionalOnProperty(name = "paygate.acquirer.mode", havingValue = "stub")
public class StubAcquirer implements AcquirerClient {

    private static final Logger log = LoggerFactory.getLogger(StubAcquirer.class);

    @Override
    public AcquirerResult authorize(UUID merchantId, String paymentMethod, long amount, String currency) {
        return switch (paymentMethod) {
            case "tok_visa", "tok_mastercard", "tok_amex" ->
                    AcquirerResult.approved("stub_" + UUID.randomUUID().toString().substring(0, 12));
            case "tok_declined" ->
                    AcquirerResult.declined("card_declined", "Your card was declined.");
            case "tok_insufficient_funds" ->
                    AcquirerResult.declined("insufficient_funds", "Your card has insufficient funds.");
            case "tok_expired" ->
                    AcquirerResult.declined("expired_card", "Your card has expired.");
            case "tok_timeout" ->
                    throw new AcquirerUnavailableException("Simulated acquirer timeout");
            default ->
                    AcquirerResult.declined("invalid_payment_method", "Unknown payment method token.");
        };
    }

    @Override
    public void capture(String acquirerReference, long amount) {
        log.debug("stub capture {} amount={}", acquirerReference, amount);
    }

    @Override
    public void voidAuthorization(String acquirerReference) {
        log.debug("stub void {}", acquirerReference);
    }

    @Override
    public void refund(String acquirerReference, long amount, String refundId) {
        log.debug("stub refund {} amount={} refundId={}", acquirerReference, amount, refundId);
    }
}