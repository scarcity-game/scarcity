package com.pessimisticit.scarcity.grazer;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

/**
 * Plays the creatures that wander until confronted (#1512): every entity whose controller is {@code grazer}, in every
 * area.
 */
@SpringBootApplication
@ConfigurationPropertiesScan
public class GrazerApplication {

    public static void main(String[] args) {
        SpringApplication.run(GrazerApplication.class, args);
    }
}
