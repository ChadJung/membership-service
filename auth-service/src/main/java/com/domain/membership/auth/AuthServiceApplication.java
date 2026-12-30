package com.domain.membership.auth;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

// scanBasePackages includes com.domain.membership.common (GlobalExceptionHandler).
@SpringBootApplication(scanBasePackages = "com.domain.membership")
public class AuthServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(AuthServiceApplication.class, args);
    }
}
