package com.pessimisticit.scarcity.world.model;

/**
 * What a creature's body is made of (docs/resources.md, "Bodies"), from its prototype: whether it
 * has {@code bones}, so its corpse ends as bones rather than nothing. An entity with no body (a
 * pillar, a wall) leaves no corpse. Whether it bleeds is the creature's {@code bloodColor}.
 */
public record Body(boolean bones) {
}
