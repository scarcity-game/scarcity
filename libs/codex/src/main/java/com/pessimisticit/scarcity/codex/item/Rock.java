package com.pessimisticit.scarcity.codex.item;

import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.WeaponStats;
import com.pessimisticit.scarcity.world.model.item.Plain;

/** A rock, as big as a fist: it hits harder than a {@link Pebble} and is harder to aim. */
public final class Rock extends Plain {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "rock";

    /** What one in the hand strikes with, and how it flies. */
    private static final WeaponStats THROWN =
            new WeaponStats("unarmed", 1.0, DamageTypes.BLUDGEONING, 0.9, 0.3, 1.0, 0.3, null);

    /** Its prototype's values: for Jackson, and its prototype ({@code ItemPrototypes}). */
    public Rock() {
        super(PROTOTYPE, "rock", Measure.COUNT, 300.0);
        makeThrowable();
    }

    @Override
    public WeaponStats thrown() {
        return THROWN;
    }
}
