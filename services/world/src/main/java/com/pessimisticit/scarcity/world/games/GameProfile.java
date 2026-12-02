package com.pessimisticit.scarcity.world.games;

import com.pessimisticit.scarcity.world.model.Owner;
import tools.jackson.databind.JsonNode;

/**
 * A kind of game a user may make with {@code POST /api/world/games} (docs/resources.md, "New games"): its name, the
 * options the form shows, and the making. One class per profile; {@link GameController} finds it by name.
 */
interface GameProfile {

    /** The {@code profile} of the request. */
    String name();

    /** What its {@code options} may be, as {@code GET /games/profiles} lists them. */
    Object options();

    /**
     * Makes the game for {@code owner} from the request's {@code options}.
     *
     * @throws com.pessimisticit.scarcity.world.model.WorldJsonException if the options don't fit (a 400)
     */
    Games.Made make(JsonNode options, Owner owner);
}
