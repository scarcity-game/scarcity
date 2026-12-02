package com.pessimisticit.scarcity.world.games;

import com.pessimisticit.scarcity.world.model.Owner;
import com.pessimisticit.scarcity.world.seed.OrbiterGame;
import org.springframework.stereotype.Component;

/**
 * The {@code orbiter} profile (#576): a copy of the test area of the user's own, the {@code orbital} service playing
 * its orbiter until it stops at its last game time. It has no options.
 */
@Component
class OrbiterProfile extends NoOptionsProfile {

    private final Games games;

    OrbiterProfile(Games games) {
        this.games = games;
    }

    @Override
    public String name() {
        return OrbiterGame.PROFILE;
    }

    @Override
    Games.Made make(Owner owner) {
        return games.orbiter(owner);
    }
}
