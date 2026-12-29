package com.paygate.payment.domain;

import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

public enum PaymentStatus {
    CREATED, AUTHORIZED, DECLINED, FAILED, CAPTURING, CAPTURED, VOIDING, VOIDED, PARTIALLY_REFUNDED, REFUNDED;

    private static final Map<PaymentStatus, Set<PaymentStatus>> ALLOWED = Map.of(
            CREATED, EnumSet.of(AUTHORIZED, DECLINED, FAILED),
            AUTHORIZED, EnumSet.of(CAPTURING, VOIDING),
            CAPTURING, EnumSet.of(CAPTURED, AUTHORIZED),
            VOIDING, EnumSet.of(VOIDED, AUTHORIZED),
            CAPTURED, EnumSet.of(PARTIALLY_REFUNDED, REFUNDED),
            PARTIALLY_REFUNDED, EnumSet.of(PARTIALLY_REFUNDED, REFUNDED),   // more partial refunds may follow
            DECLINED, EnumSet.noneOf(PaymentStatus.class),
            FAILED, EnumSet.noneOf(PaymentStatus.class),
            VOIDED, EnumSet.noneOf(PaymentStatus.class),
            REFUNDED, EnumSet.noneOf(PaymentStatus.class));

    public boolean canTransitionTo(PaymentStatus next) {
        return ALLOWED.get(this).contains(next);
    }
}