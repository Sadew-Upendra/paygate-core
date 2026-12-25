package com.paygate.vault;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class TokenVaultApplication {
    public static void main(String[] args) {
        SpringApplication.run(TokenVaultApplication.class, args);
    }
}