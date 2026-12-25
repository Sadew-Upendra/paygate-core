package com.paygate.simulator.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "paygate.security")
public record SecurityProperties(String internalToken) {}