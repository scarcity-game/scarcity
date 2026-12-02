package com.pessimisticit.scarcity.world.games;

import com.pessimisticit.scarcity.world.model.Owner;
import com.pessimisticit.scarcity.world.seed.DiveGame;
import org.springframework.stereotype.Component;

/**
 * The {@code dive} profile (#504): a dive game of the user's own, the {@code diver} service playing its diver down
 * the levels until it stops at its last depth. It has no options.
 */
@Component
class DiveProfile extends NoOptionsProfile {

    private final Games games;

    DiveProfile(Games games) {
        this.games = games;
    }

    @Override
    public String name() {
        return DiveGame.PROFILE;
    }

    @Override
    Games.Made make(Owner owner) {
        return games.dive(owner);
    }
}
