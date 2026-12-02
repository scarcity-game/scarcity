package com.pessimisticit.scarcity.world.games;

import com.pessimisticit.scarcity.world.model.Owner;
import com.pessimisticit.scarcity.world.model.WorldJsonException;
import java.util.Map;
import tools.jackson.databind.JsonNode;

/** A profile with no options (dive, orbiter): the request's {@code options} must be {@code {}}. */
abstract class NoOptionsProfile implements GameProfile {

    /** No options: {@code {}}. */
    @Override
    public final Map<String, Object> options() {
        return Map.of();
    }

    @Override
    public final Games.Made make(JsonNode options, Owner owner) {
        if (!options.isObject() || !options.isEmpty()) {
            throw new WorldJsonException("game at 'options': the " + name() + " profile has no options, got "
                    + options, "options", null);
        }
        return make(owner);
    }

    /** Makes the game for {@code owner}. */
    abstract Games.Made make(Owner owner);
}
