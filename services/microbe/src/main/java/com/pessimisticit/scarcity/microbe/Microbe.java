package com.pessimisticit.scarcity.microbe;

import com.pessimisticit.scarcity.behaviour.Behaviours;
import com.pessimisticit.scarcity.behaviour.Intelligence;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * An unthinking creature: it strikes what is in reach, else moves or waits at random. The first of these that has
 * something to do takes the turn.
 */
@Configuration(proxyBeanMethods = false)
class Microbe {

    @Bean
    Intelligence intelligence(Behaviours can) {
        return new Intelligence(
                can.sleep(),
                can.strike(),
                can.either(can.first(can.drift(), can.wander()), can.pause()));
    }
}
