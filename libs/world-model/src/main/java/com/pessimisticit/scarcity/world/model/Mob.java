package com.pessimisticit.scarcity.world.model;

/**
 * A creature or a thing that moves: a mouse, a pebble in flight. A creature of the game is a mob class
 * ({@link com.pessimisticit.scarcity.world.model.mob.Species}); a thing that moves is a JSON prototype.
 */
@StoredResource
public class Mob extends Creature {

    /** For Jackson. */
    private Mob() {
    }

    public Mob(String prototype, String name) {
        super(prototype, name);
        validate();
    }

    /** A mob class's blank, of {@code category}, not validated yet. */
    protected Mob(String prototype, String name, String category) {
        super(prototype, name, category);
    }

    @Override
    public EntityKind entityKind() {
        return EntityKind.MOB;
    }
}
