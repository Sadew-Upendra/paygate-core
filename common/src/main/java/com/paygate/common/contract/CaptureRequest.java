package com.paygate.common.contract;

public record CaptureRequest(String reference, long amount) {}