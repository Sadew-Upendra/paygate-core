package com.paygate.payment.domain;

import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

public enum PaymentStatus {
    CREATED, AUTHORIZED, DECLINED, FAILED, CAPTURED, VOIDED;

    private static final Map<PaymentStatus, Set<PaymentStatus>> ALLOWED = Map.of(
            CREATED, EnumSet.of(AUTHORIZED, DECLINED, FAILED),
            AUTHORIZED, EnumSet.of(CAPTURED, VOIDED),
            DECLINED, EnumSet.noneOf(PaymentStatus.class),
            FAILED, EnumSet.noneOf(PaymentStatus.class),
            CAPTURED, EnumSet.noneOf(PaymentStatus.class),   // refunds arrive in Phase 4
            VOIDED, EnumSet.noneOf(PaymentStatus.class));

    public boolean canTransitionTo(PaymentStatus next) {
        return ALLOWED.get(this).contains(next);
    }
}