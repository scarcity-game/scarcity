package com.pessimisticit.scarcity.world.play;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.pessimisticit.scarcity.world.model.Check;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.WorldJson;
import java.util.Set;
import tools.jackson.databind.JsonNode;

/**
 * The body of {@code POST /api/world/go} (docs/actions.md, "Going somewhere").
 *
 * @param ifVersion the entity version the choice was made on; null: any
 * @param loot what it picks up on the way
 */
record GoRequest(String entity, Long ifVersion, Goal goal, Loot loot) {

    /** The {@code to} of a walk to whatever there is to pick up. */
    static final String COLLECT = "loot";

    GoRequest {
        Check.of("entity").text(entity);
        Check.of("to").required(goal);
    }

    /**
     * As it is sent.
     *
     * @param to a point, a creature's id, or {@code "loot"}
     * @param distance with a creature: metres, {@code "strike"} or {@code "throw"}; else null
     * @param item with {@code "throw"}: what is to be thrown; else null
     * @param pickUp the kinds of things to pick up on the way; null: none
     */
    record Body(@JsonProperty(required = true) String entity, Long ifVersion,
            @JsonProperty(required = true) JsonNode to, JsonNode distance, String item, Set<Loot.Kind> pickUp) {
    }

    @JsonCreator(mode = JsonCreator.Mode.DELEGATING)
    static GoRequest of(Body body) {
        Loot loot = new Loot(body.pickUp() == null ? Set.of() : body.pickUp());
        return new GoRequest(body.entity(), body.ifVersion(), goal(body, loot), loot);
    }

    private static Goal goal(Body body, Loot loot) {
        JsonNode to = body.to();
        boolean collects = to.isString() && to.stringValue().equals(COLLECT);
        if (to.isString() && !collects) {
            return new Goal.Creature(to.stringValue(), Distance.named(words(body.distance()), body.item()));
        }
        if (body.distance() != null || body.item() != null) {
            throw new IllegalArgumentException("distance: only with a creature to go up to");
        }
        return collects ? new Goal.Collect(loot)
                : new Goal.Point(WorldJson.MODEL.fromJson(to, Position.class, "to"));
    }

    /** A number as it is, and a word that isn't one. */
    private static String words(JsonNode distance) {
        Check.of("distance").required(distance);
        if (distance.isNumber()) {
            return distance.asString();
        }
        if (!distance.isString() || !distance.stringValue().chars().allMatch(Character::isLetter)) {
            throw new IllegalArgumentException("distance: must be metres, \"strike\" or \"throw\", got " + distance);
        }
        return distance.stringValue();
    }
}
