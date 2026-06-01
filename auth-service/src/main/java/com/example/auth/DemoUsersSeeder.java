package com.example.auth;

import java.util.Set;

import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.password.PasswordEncoder;

@Configuration
public class DemoUsersSeeder {

    @Bean
    CommandLineRunner seedDemoUsers(AppUserRepository users, PasswordEncoder passwordEncoder) {
        return args -> {
            if (!users.existsByUsername("user")) {
                users.save(new AppUser(
                        "user",
                        passwordEncoder.encode("password"),
                        Set.of("USER")
                ));
            }

            if (!users.existsByUsername("admin")) {
                users.save(new AppUser(
                        "admin",
                        passwordEncoder.encode("admin"),
                        Set.of("USER", "ADMIN")
                ));
            }
        };
    }
}
