package com.paygate.payment.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "paygate.ledger")
public record LedgerClientProperties(String baseUrl) {}