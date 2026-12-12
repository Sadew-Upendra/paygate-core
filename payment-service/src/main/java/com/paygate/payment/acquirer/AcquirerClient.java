package com.paygate.payment.acquirer;

public interface AcquirerClient {
    AcquirerResult authorize(String paymentMethod, long amount, String currency);

    void capture(String acquirerReference, long amount);

    void voidAuthorization(String acquirerReference);
}