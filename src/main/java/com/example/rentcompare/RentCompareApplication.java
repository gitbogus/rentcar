package com.example.rentcompare;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class RentCompareApplication {
    public static void main(String[] args) {
        SpringApplication.run(RentCompareApplication.class, args);
    }
}
