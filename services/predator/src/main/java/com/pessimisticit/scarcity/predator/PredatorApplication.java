package com.pessimisticit.scarcity.predator;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

/** Plays the hunting beasts (#1511): every entity whose controller is {@code predator}, in every area. */
@SpringBootApplication
@ConfigurationPropertiesScan
public class PredatorApplication {

    public static void main(String[] args) {
        SpringApplication.run(PredatorApplication.class, args);
    }
}
