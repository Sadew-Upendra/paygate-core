package com.paygate.common.contract;

import java.util.UUID;

/** type is CAPTURE or REFUND. reference is the idempotency key, e.g. "capture:<paymentId>". */
public record LedgerPostRequest(String reference, String type, UUID merchantId, UUID paymentId,
                                UUID refundId, String currency, long amount) {}