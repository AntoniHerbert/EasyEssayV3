package com.easyessay;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;

@SpringBootApplication
@EnableAsync
public class EasyEssayApplication {

    public static void main(String[] args) {
        SpringApplication.run(EasyEssayApplication.class, args);
    }
}
