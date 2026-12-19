package com.ecosolicitud;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class EcoSolicitudApplication {

    public static void main(String[] args) {
        SpringApplication.run(EcoSolicitudApplication.class, args);
    }
}
