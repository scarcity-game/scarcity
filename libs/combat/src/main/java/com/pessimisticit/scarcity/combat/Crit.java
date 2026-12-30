package com.pessimisticit.scarcity.combat;

import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.EntityKind;
import com.pessimisticit.scarcity.world.model.item.Weapon;
import com.pessimisticit.scarcity.world.model.rules.Proc;

/** {@code crit}: a hit that does {@link #DAMAGE} times the damage. Every weapon item is made with a chance of it. */
final class Crit implements Proc {

    static final String NAME = Weapon.CRIT;

    static final double DAMAGE = 2.0;

    @Override
    public String name() {
        return NAME;
    }

    /** Only a player's character crits, whoever plays it, so that no mob kills one by a stroke of luck. */
    @Override
    public boolean worksFor(Entity striker) {
        return striker.entityKind() == EntityKind.PLAYER;
    }

    @Override
    public double damage() {
        return DAMAGE;
    }
}
