package com.pessimisticit.scarcity.world.model;

/**
 * What a creature's body is made of (docs/resources.md, "Bodies"), from its prototype: whether it
 * has {@code bones}, so its corpse ends as bones rather than nothing, and the {@code blood} it
 * bleeds, the prototype of the stain a wound leaves ({@code blood}), null when it doesn't bleed.
 * An entity with no body (a pillar, a wall) leaves no corpse.
 */
public record Body(boolean bones, String blood) {

    public Body {
        blood = blood == null ? null : Check.text(blood, "blood");
    }

    /** Whether a wound leaves a stain. */
    public boolean bleeds() {
        return blood != null;
    }
}
