package com.mobilebank;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class MobileBankApplication {
    public static void main(String[] args) {
        SpringApplication.run(MobileBankApplication.class, args);
    }
}
