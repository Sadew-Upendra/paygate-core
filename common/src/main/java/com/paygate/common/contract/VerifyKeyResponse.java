package com.paygate.common.contract;

import java.util.UUID;

public record VerifyKeyResponse(boolean valid, UUID merchantId, UUID keyId, String mode) {
    public static VerifyKeyResponse invalid() {
        return new VerifyKeyResponse(false, null, null, null);
    }
}