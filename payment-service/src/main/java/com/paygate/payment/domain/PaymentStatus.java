package com.paygate.payment.domain;

import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

public enum PaymentStatus {
    CREATED, AUTHORIZED, DECLINED, FAILED, CAPTURING, CAPTURED, VOIDING, VOIDED;

    private static final Map<PaymentStatus, Set<PaymentStatus>> ALLOWED = Map.of(
            CREATED, EnumSet.of(AUTHORIZED, DECLINED, FAILED),
            AUTHORIZED, EnumSet.of(CAPTURING, VOIDING),
            CAPTURING, EnumSet.of(CAPTURED, AUTHORIZED),
            VOIDING, EnumSet.of(VOIDED, AUTHORIZED),
            DECLINED, EnumSet.noneOf(PaymentStatus.class),
            FAILED, EnumSet.noneOf(PaymentStatus.class),
            CAPTURED, EnumSet.noneOf(PaymentStatus.class),
            VOIDED, EnumSet.noneOf(PaymentStatus.class));

    public boolean canTransitionTo(PaymentStatus next) {
        return ALLOWED.get(this).contains(next);
    }
}