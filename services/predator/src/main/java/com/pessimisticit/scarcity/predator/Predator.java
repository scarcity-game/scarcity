package com.pessimisticit.scarcity.predator;

import com.pessimisticit.scarcity.behaviour.Behaviours;
import com.pessimisticit.scarcity.behaviour.Intelligence;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * A hunting beast: it hunts, closes in with its pack, and once badly hurt flees until it has healed. The first of these
 * that has something to do takes the turn.
 */
@Configuration(proxyBeanMethods = false)
class Predator {

    @Bean
    Intelligence intelligence(Behaviours can) {
        return new Intelligence(
                can.takePrize(),
                can.loseNerve(),
                can.sleep(),
                can.yell(),
                can.flee(),
                can.gather(),
                can.strike(),
                can.chase(),
                can.follow(),
                can.trackNewAttack(),
                can.search(),
                can.trackAttack(),
                can.listen(),
                can.roam(),
                can.pause());
    }
}
