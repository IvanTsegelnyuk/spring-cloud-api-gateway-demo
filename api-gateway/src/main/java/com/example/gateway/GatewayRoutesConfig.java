package com.example.gateway;

import org.springframework.cloud.gateway.route.RouteLocator;
import org.springframework.cloud.gateway.route.builder.RouteLocatorBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class GatewayRoutesConfig {

    @Bean
    RouteLocator routes(RouteLocatorBuilder builder, DemoRoutesProperties routes) {
        return builder.routes()
                .route("auth-service", route -> route
                        .path("/auth/**")
                        .uri(routes.authServiceUrl()))
                .route("order-service", route -> route
                        .path("/orders/**")
                        .uri(routes.orderServiceUrl()))
                .route("catalog-service", route -> route
                        .path("/products/**")
                        .uri(routes.catalogServiceUrl()))
                .route("inventory-service", route -> route
                        .path("/inventory/**")
                        .uri(routes.inventoryServiceUrl()))
                .build();
    }
}

