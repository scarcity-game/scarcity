package com.pessimisticit.scarcity.codex.item;

import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.WeaponStats;
import com.pessimisticit.scarcity.world.model.item.Plain;

/** A dart: light, straight-flying and good for many throws. */
public final class Dart extends Plain {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "dart";

    /** What one in the hand strikes with, and how it flies. */
    private static final WeaponStats THROWN =
            new WeaponStats("unarmed", 1.0, DamageTypes.PIERCING, 1.15, 0.3, 1.0, 0.8, null);

    /** Its prototype's values: for Jackson, and its prototype ({@code ItemPrototypes}). */
    public Dart() {
        super(PROTOTYPE, "dart", Measure.COUNT, 150.0);
        makeThrowable();
    }

    @Override
    public WeaponStats thrown() {
        return THROWN;
    }
}
