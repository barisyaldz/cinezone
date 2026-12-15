package com.justwatch.api;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;


@SpringBootApplication
@EnableScheduling
public class JustwatchApiApplication {
    public static void main(String[] args) {
        SpringApplication.run(JustwatchApiApplication.class, args);
    }
}
