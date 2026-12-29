package com.paygate.ledger.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "paygate.ledger")
public record LedgerProperties(int feeBps, long fixedFee) {}