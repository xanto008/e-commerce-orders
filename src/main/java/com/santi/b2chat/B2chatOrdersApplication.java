package com.santi.b2chat;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.scheduling.annotation.EnableAsync;

@SpringBootApplication
@EnableAsync
@EnableCaching
public class B2chatOrdersApplication {

    public static void main(String[] args) {
        SpringApplication.run(B2chatOrdersApplication.class, args);
    }

}
