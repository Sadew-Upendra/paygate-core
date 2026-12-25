package com.paygate.common.contract;

import java.util.UUID;

public record DetokenizeRequest(String token, UUID merchantId) {}