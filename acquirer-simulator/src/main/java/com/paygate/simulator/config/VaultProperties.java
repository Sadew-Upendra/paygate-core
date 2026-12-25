package com.paygate.simulator.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "paygate.vault")
public record VaultProperties(String baseUrl) {}