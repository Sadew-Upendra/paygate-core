package com.paygate.payment.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

@ConfigurationProperties(prefix = "paygate.acquirer")
public record AcquirerProperties(String mode, String baseUrl, Duration connectTimeout, Duration readTimeout) {}