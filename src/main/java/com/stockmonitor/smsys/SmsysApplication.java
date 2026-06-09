package com.stockmonitor.smsys;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@MapperScan("com.stockmonitor.smsys.mapper")
@EnableScheduling
public class SmsysApplication {

    public static void main(String[] args) {
        SpringApplication.run(SmsysApplication.class, args);
    }

}
