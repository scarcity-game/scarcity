package com.pessimisticit.scarcity.world.model.rules;

import com.pessimisticit.scarcity.world.model.Entity;
import java.util.Objects;

/**
 * An entity that died in an advance ({@code die}), for the caller: a character's death may end its game
 * (docs/resources.md, "Game status").
 *
 * @param dead it as it was when it died
 * @param killer whose action killed it, as it was then; null when it is gone, or the dead one's own
 * @param time the game time it died at
 */
public record Death(Entity dead, Entity killer, double time) {

    public Death {
        Objects.requireNonNull(dead, "dead");
    }
}
