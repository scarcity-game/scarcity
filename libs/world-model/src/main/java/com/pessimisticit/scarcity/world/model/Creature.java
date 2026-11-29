package com.pessimisticit.scarcity.world.model;

/**
 * A mob, an npc or a player: an entity that may have a {@link Body} (docs/resources.md, "Bodies"),
 * from its prototype, and so leaves a corpse when it dies. {@code body} is null, and absent in
 * JSON, on one that has none (a pebble in flight, the orbiter).
 */
public abstract class Creature extends Entity {

    private Body body;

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

    /** The same creature with this body; null drops it. */
    public final Creature withBody(Body newBody) {
        Creature copy = copy();
        copy.body = newBody;
        return copy;
    }
}
