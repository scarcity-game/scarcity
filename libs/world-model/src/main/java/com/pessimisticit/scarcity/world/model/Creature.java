package com.pessimisticit.scarcity.world.model;

import java.util.Optional;

/**
 * A mob, an npc or a player: an entity that may have a {@link Body} (docs/resources.md, "Bodies"),
 * from its prototype, and so leaves a corpse when it dies. {@code body} is null, and absent in
 * JSON, on one that has none (a pebble in flight, the orbiter). {@code bloodColor} is the colour of
 * the blood it bleeds when hit ({@code bleed}), absent on one that doesn't bleed (an ooze, a spectre).
 */
public abstract class Creature extends Entity {

    private Body body;

    private BloodColor bloodColor;

    /** For Jackson. */
    protected Creature() {
    }

    protected Creature(String prototype, String name) {
        super(prototype, name);
    }

    /** What its body is made of; null when it has none, and leaves no corpse. */
    public Body body() {
        return body;
    }

    /** The colour of its blood; empty when it doesn't bleed. */
    public Optional<BloodColor> bloodColor() {
        return Optional.ofNullable(bloodColor);
    }

    /** The same creature with this blood; null: it doesn't bleed. */
    public final Creature withBloodColor(BloodColor newBloodColor) {
        Creature copy = copy();
        copy.bloodColor = newBloodColor;
        return copy;
    }

    /** The same creature with this body; null drops it. */
    public final Creature withBody(Body newBody) {
        Creature copy = copy();
        copy.body = newBody;
        return copy;
    }
}
