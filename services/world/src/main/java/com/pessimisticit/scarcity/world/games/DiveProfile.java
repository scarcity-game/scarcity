package com.pessimisticit.scarcity.world.games;

import com.pessimisticit.scarcity.world.model.Owner;
import com.pessimisticit.scarcity.world.model.WorldJsonException;
import com.pessimisticit.scarcity.world.seed.DiveGame;
import java.util.Map;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;

/**
 * The {@code dive} profile (#504): a dive game of the user's own, the {@code diver} service playing its diver down
 * the levels until it stops at its last depth. It has no options: the request's must be {@code {}}.
 */
@Component
class DiveProfile implements GameProfile {

    private final Games games;

    DiveProfile(Games games) {
        this.games = games;
    }

    @Override
    public String name() {
        return DiveGame.PROFILE;
    }

    @Override
    public Map<String, Object> options() {
        return Map.of();
    }

    @Override
    public Games.Made make(JsonNode options, Owner owner) {
        if (!options.isObject() || !options.isEmpty()) {
            throw new WorldJsonException("game at 'options': the " + name() + " profile has no options, got "
                    + options, "options", null);
        }
        return games.dive(owner);
    }
}
