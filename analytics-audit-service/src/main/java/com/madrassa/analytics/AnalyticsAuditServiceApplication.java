package com.madrassa.analytics;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;

@SpringBootApplication
@EnableFeignClients
public class AnalyticsAuditServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(AnalyticsAuditServiceApplication.class, args);
    }
}
