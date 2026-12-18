package com.pessimisticit.scarcity.combat.sim;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.pessimisticit.scarcity.world.model.Attributes;
import com.pessimisticit.scarcity.world.model.Check;
import com.pessimisticit.scarcity.world.model.Prototypes;

/**
 * The human fighter, an adventurer: what it has at level 1. No species of the game is a person, so it is built on a
 * prototype of the right body and slots; fists are the rules' default fist, and its hp and skills follow its level.
 *
 * @param base the prototype to build on for its category and body, a humanoid mob such as {@code goblin}
 * @param maxHp its hp at level 1
 * @param hpPerLevel the hp each level after the first adds, as {@code level-up} adds an entity's {@code hpPerLevel}: a
 *     player levels, so it is near a species' hp per level (3 to 4.5), not the 10% of {@code maxHp} that is a mob's
 *     default
 */
public record Fighter(
        @JsonProperty(required = true) String base,
        @JsonProperty(required = true) String name,
        @JsonProperty(required = true) double strength,
        @JsonProperty(required = true) double dexterity,
        @JsonProperty(required = true) double intelligence,
        @JsonProperty(required = true) double maxHp,
        @JsonProperty(required = true) double hpPerLevel,
        @JsonProperty(required = true) double radius,
        @JsonProperty(required = true) double mass) {

    public Fighter {
        Check.text(base, "base");
        Check.text(name, "name");
        new Attributes(1.0, strength, dexterity, intelligence);
        Check.positive(maxHp, "maxHp");
        Check.positive(hpPerLevel, "hpPerLevel");
        Check.positive(radius, "radius");
        Check.positive(mass, "mass");
        Prototypes.get(base);
    }
}
