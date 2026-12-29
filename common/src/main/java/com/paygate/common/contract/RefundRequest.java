package com.paygate.common.contract;

public record RefundRequest(String reference, long amount, String refundId) {}