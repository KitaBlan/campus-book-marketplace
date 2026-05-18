package com.campusbook;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@MapperScan("com.campusbook.mapper")
@EnableScheduling
public class CampusBookApplication {
    public static void main(String[] args) {
        SpringApplication.run(CampusBookApplication.class, args);
    }
}
