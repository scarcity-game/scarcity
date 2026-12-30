package com.pessimisticit.scarcity.codex.item;

import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.ItemTemplate;
import com.pessimisticit.scarcity.world.model.WeaponStats;
import com.pessimisticit.scarcity.world.model.item.Plain;

/** A pebble: a {@link Plain}. */
public final class Pebble extends Plain {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "pebble";

    /** What a stone in the hand strikes with. */
    private static final WeaponStats THROWN =
            new WeaponStats("unarmed", 1.0, DamageTypes.BLUDGEONING, 1.0, 0.3, 1.0, 0.5, null);

    /** Its prototype's values: for Jackson, and its prototype ({@code ItemPrototypes}). */
    public Pebble() {
        super(PROTOTYPE, "pebble", Measure.COUNT, 30.0);
        makeThrowable();
    }

    @Override
    public WeaponStats thrown() {
        return THROWN;
    }

    /** Half of them break into rubble. */
    @Override
    public Breakage breakage() {
        return new Breakage(0.5, new ItemTemplate(Rubble.PROTOTYPE));
    }
}
