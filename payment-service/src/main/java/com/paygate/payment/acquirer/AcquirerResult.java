package com.paygate.payment.acquirer;

public record AcquirerResult(boolean approved, String reference, String declineCode, String declineMessage) {
    public static AcquirerResult approved(String reference) {
        return new AcquirerResult(true, reference, null, null);
    }

    public static AcquirerResult declined(String code, String message) {
        return new AcquirerResult(false, null, code, message);
    }
}