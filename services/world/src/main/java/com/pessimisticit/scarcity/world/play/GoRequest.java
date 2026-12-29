package com.pessimisticit.scarcity.world.play;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.pessimisticit.scarcity.world.model.Check;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.WorldJson;
import tools.jackson.databind.JsonNode;

/**
 * The body of {@code POST /api/world/go} (docs/actions.md, "Going somewhere").
 *
 * @param ifVersion the entity version the choice was made on; null: any
 */
record GoRequest(String entity, Long ifVersion, Goal goal) {

    GoRequest {
        Check.of("entity").text(entity);
        Check.of("to").required(goal);
    }

    /**
     * @param to a point, or a creature's id
     * @param distance with a creature: metres, {@code "strike"} or {@code "throw"}; else null
     * @param item with {@code "throw"}: what is to be thrown; else null
     */
    @JsonCreator
    static GoRequest of(
            @JsonProperty(value = "entity", required = true) String entity,
            @JsonProperty("ifVersion") Long ifVersion,
            @JsonProperty(value = "to", required = true) JsonNode to,
            @JsonProperty("distance") JsonNode distance,
            @JsonProperty("item") String item) {
        if (to.isString()) {
            return new GoRequest(entity, ifVersion,
                    new Goal.Creature(to.stringValue(), Distance.named(words(distance), item)));
        }
        if (distance != null || item != null) {
            throw new IllegalArgumentException("distance: only with a creature to go up to");
        }
        return new GoRequest(entity, ifVersion, new Goal.Point(WorldJson.MODEL.fromJson(to, Position.class, "to")));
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
