package com.paygate.vault.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;

@ConfigurationProperties(prefix = "paygate.vault")
public record VaultProperties(String masterKey, int keyVersion, String fingerprintKey, List<String> allowedTestCards) {

}