package com.kds.coordinador;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.scheduling.annotation.EnableScheduling;

import com.kds.coordinador.config.NodosProperties;

@SpringBootApplication
@EnableScheduling
@EnableConfigurationProperties(NodosProperties.class)
public class MsCoordinadorApplication {

    public static void main(String[] args) {
        SpringApplication.run(MsCoordinadorApplication.class, args);
    }
}
