package com.paygate.payment.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

@ConfigurationProperties(prefix = "paygate.idempotency")
public record IdempotencyProperties(Duration ttl, Duration lockTtl) {}