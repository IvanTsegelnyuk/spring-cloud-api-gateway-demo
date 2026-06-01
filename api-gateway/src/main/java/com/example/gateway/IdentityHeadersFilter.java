package com.example.gateway;

import java.util.stream.Collectors;

import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;

@Configuration
public class IdentityHeadersFilter {

    @Bean
    GlobalFilter userIdentityHeaders() {
        return (exchange, chain) -> exchange.getPrincipal()
                .cast(Authentication.class)
                .map(authentication -> {
                    String roles = authentication.getAuthorities().stream()
                            .map(GrantedAuthority::getAuthority)
                            .map(role -> role.replaceFirst("^ROLE_", ""))
                            .collect(Collectors.joining(","));

                    ServerHttpRequest request = exchange.getRequest().mutate()
                            .headers(headers -> {
                                headers.remove("X-User-Name");
                                headers.remove("X-User-Roles");
                                headers.add("X-User-Name", authentication.getName());
                                headers.add("X-User-Roles", roles);
                            })
                            .build();

                    return exchange.mutate().request(request).build();
                })
                .defaultIfEmpty(exchange)
                .flatMap(chain::filter);
    }
}

