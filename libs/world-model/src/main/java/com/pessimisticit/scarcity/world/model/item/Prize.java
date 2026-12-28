package com.pessimisticit.scarcity.world.model.item;

import com.pessimisticit.scarcity.world.model.StoredResource;

/**
 * What a dungeon is gone down for (docs/items.md, "The prize"): the game is won as a player picks it up, and an
 * intelligence that sees one goes for it, for its {@link #might}.
 */
@StoredResource
public abstract class Prize extends Plain {

    /** One of a kind, of {@code grams}. */
    protected Prize(String prototype, String name, double grams) {
        super(prototype, name, Measure.UNIQUE, grams);
    }

    /** What the strength, dexterity, intelligence and skills of the creature that holds it are multiplied by. */
    public abstract double might();
}
