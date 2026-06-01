package com.example.orders;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClient;

@Configuration
public class OrderConfig {

    @Bean
    RestClient catalogRestClient(RestClient.Builder builder, @Value("${services.catalog-url}") String catalogUrl) {
        return builder.baseUrl(catalogUrl).build();
    }
}

