package com.pessimisticit.scarcity.world.model;

import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * The weapon a creature has in its main hand (docs/items.md, "Weapons"): the equipped item's {@link WeaponStats} and
 * its {@code mass} in grams, which slows the blow. Derived from the creature's items, which the engine keeps it in
 * step with.
 */
public record Wielding(
        @JsonProperty(required = true) WeaponStats weapon,
        @JsonProperty(required = true) double mass) {

    public Wielding {
        Check.of("weapon").required(weapon);
        Check.of("mass").positive(mass);
    }
}
