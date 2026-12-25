package com.paygate.common.contract;

import java.util.UUID;

public record AuthorizeRequest(String token, UUID merchantId, long amount, String currency) {}