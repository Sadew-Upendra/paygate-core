package com.paygate.payment.acquirer;

import java.util.UUID;

public interface AcquirerClient {
    AcquirerResult authorize(UUID merchantId, String paymentMethod, long amount, String currency);

    void capture(String acquirerReference, long amount);

    void voidAuthorization(String acquirerReference);

    void refund(String acquirerReference, long amount, String refundId);
}