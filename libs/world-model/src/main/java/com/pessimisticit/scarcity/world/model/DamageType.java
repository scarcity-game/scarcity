package com.pessimisticit.scarcity.world.model;

import java.util.Locale;

/**
 * The kinds of damage a blow does (docs/resources.md, "Weapons"). {@link DamageTypes} splits a blow by them and
 * {@link Protection} is armour against each. Magic types will join through the same per-type maps.
 */
public enum DamageType {
    SLASHING,
    PIERCING,
    BLUDGEONING;

    /** Its name as JSON keys write it: {@code slashing}, {@code piercing}, {@code bludgeoning}. */
    public String key() {
        return name().toLowerCase(Locale.ROOT);
    }
}
