package com.paygate.gateway.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.reactive.function.client.WebClient;

@Configuration
public class WebClientConfig {

    @Bean
    WebClient merchantServiceClient(@Value("${paygate.services.merchant-url}") String baseUrl) {
        return WebClient.builder().baseUrl(baseUrl).build();
    }
}