package com.dsapractice.reconciliation;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import com.dsapractice.reconciliation.config.ReconciliationProperties;

@SpringBootApplication
@EnableConfigurationProperties(ReconciliationProperties.class)
public class ReconciliationApplication {
    public static void main(String[] args) {
        SpringApplication.run(ReconciliationApplication.class, args);
    }
}
