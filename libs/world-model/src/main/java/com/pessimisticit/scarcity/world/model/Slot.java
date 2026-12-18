package com.pessimisticit.scarcity.world.model;

import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * Where a creature wears or wields an item (docs/resources.md, "Equipment"). A creature's {@link Category} names
 * the slots it has; an item's {@code slots} are the ones it fills when equipped (a two-handed weapon fills both
 * hands). The order here is the order every list of slots is written in.
 */
public enum Slot {
    @JsonProperty("hand.main") HAND_MAIN("hand.main"),
    @JsonProperty("hand.off") HAND_OFF("hand.off"),
    @JsonProperty("head") HEAD("head"),
    @JsonProperty("neck") NECK("neck"),
    @JsonProperty("body") BODY("body"),
    @JsonProperty("cloak") CLOAK("cloak"),
    @JsonProperty("bracelet") BRACELET("bracelet"),
    @JsonProperty("ring") RING("ring"),
    @JsonProperty("hands") HANDS("hands"),
    @JsonProperty("legs") LEGS("legs"),
    @JsonProperty("boots") BOOTS("boots"),
    @JsonProperty("barding") BARDING("barding");

    private final String wire;

    Slot(String wire) {
        this.wire = wire;
    }

    /** Its name in JSON and in messages. */
    public String wire() {
        return wire;
    }
}
