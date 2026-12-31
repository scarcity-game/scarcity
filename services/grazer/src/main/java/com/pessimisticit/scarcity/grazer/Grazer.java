package com.pessimisticit.scarcity.grazer;

import com.pessimisticit.scarcity.behaviour.Behaviours;
import com.pessimisticit.scarcity.behaviour.Intelligence;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * A creature that wanders, whoever is in sight, until it is confronted; then it flees or fights, by species, until it
 * has calmed down. The first of these that has something to do takes the turn.
 */
@Configuration(proxyBeanMethods = false)
class Grazer {

    @Bean
    Intelligence intelligence(Behaviours can) {
        return new Intelligence(
                can.takePrize(),
                can.confront(),
                can.sleep(),
                can.whenConfronted(
                        can.yell(),
                        can.ifTimid(can.flee()),
                        can.withdraw(),
                        can.contemplate(can.fight()),
                        can.trackNewAttack(),
                        can.search(),
                        can.trackAttack(),
                        can.pause()),
                can.graze(),
                can.pause());
    }
}
