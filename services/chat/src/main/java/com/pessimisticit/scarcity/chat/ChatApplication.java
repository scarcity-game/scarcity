package com.pessimisticit.scarcity.chat;

import com.pessimisticit.scarcity.resourcemodel.autoconfigure.ResourceApiAutoConfiguration;
import com.pessimisticit.scarcity.resourcemodel.autoconfigure.ResourceModelAutoConfiguration;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.scheduling.annotation.EnableScheduling;

/** Of {@code libs/resource-model} only the named channels are used: no store, subscriber or resource API. */
@SpringBootApplication(exclude = {ResourceModelAutoConfiguration.class, ResourceApiAutoConfiguration.class})
@ConfigurationPropertiesScan
@EnableScheduling
public class ChatApplication {

    public static void main(String[] args) {
        SpringApplication.run(ChatApplication.class, args);
    }
}
