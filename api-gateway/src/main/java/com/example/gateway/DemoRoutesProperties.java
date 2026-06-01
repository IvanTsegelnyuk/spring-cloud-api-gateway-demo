package com.example.gateway;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "demo.routes")
public record DemoRoutesProperties(
        String authServiceUrl,
        String orderServiceUrl,
        String catalogServiceUrl,
        String inventoryServiceUrl
) {
}

