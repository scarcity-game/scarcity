package com.pessimisticit.scarcity.world.games;

import com.pessimisticit.scarcity.world.model.character.Characters;
import com.pessimisticit.scarcity.world.model.rules.Dungeon;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** The content new games are made from. */
@Configuration(proxyBeanMethods = false)
public class GamesConfig {

    /** The races, classes and backgrounds of new characters: the game's content's. */
    @Bean
    Characters characters() {
        return Characters.standard();
    }

    /** What the levels of a descent are made from. */
    @Bean
    Dungeon dungeon() {
        return Dungeon.standard();
    }
}
