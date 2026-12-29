package com.pessimisticit.scarcity.world.model;



/**
 * The kinds of damage a blow does (docs/items.md, "Weapons"). {@link DamageTypes} splits a blow by them and
 * {@link Protection} is armour against each. Magic types will join through the same per-type maps.
 */
public enum DamageType implements WireNamed {
    SLASHING,
    PIERCING,
    BLUDGEONING;
}
