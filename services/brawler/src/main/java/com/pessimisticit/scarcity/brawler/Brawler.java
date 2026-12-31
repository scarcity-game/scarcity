package com.pessimisticit.scarcity.brawler;

import com.pessimisticit.scarcity.behaviour.Behaviours;
import com.pessimisticit.scarcity.behaviour.Intelligence;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * A fighter: it goes for any foe, weighs its ways to fight, and never runs from one it can get at. The first of these
 * that has something to do takes the turn.
 */
@Configuration(proxyBeanMethods = false)
class Brawler {

    @Bean
    Intelligence intelligence(Behaviours can) {
        return new Intelligence(
                can.takePrize(),
                can.sleep(),
                can.yell(),
                can.withdraw(),
                can.contemplate(can.fight()),
                can.follow(),
                can.contemplate(can.trackNewAttack(), can.search(), can.trackAttack(), can.listen(), can.roam()),
                can.pause());
    }
}
