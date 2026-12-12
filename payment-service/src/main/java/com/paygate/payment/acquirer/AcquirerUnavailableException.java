package com.paygate.payment.acquirer;

public class AcquirerUnavailableException extends RuntimeException {
    public AcquirerUnavailableException(String message) {
        super(message);
    }
}