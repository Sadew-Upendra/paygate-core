package com.paygate.merchant.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "paygate.security")
public record SecurityProperties(String internalToken, String apiKeyPepper) {}