package com.paygate.simulator.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

@ConfigurationProperties(prefix = "paygate.simulator")
public record SimulatorProperties(Duration timeoutDelay) {}