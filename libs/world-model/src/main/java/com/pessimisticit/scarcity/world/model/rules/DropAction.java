package com.pessimisticit.scarcity.world.model.rules;

import com.pessimisticit.scarcity.world.model.Item;

/**
 * {@code drop}: puts down {@code params.item}, which the entity carries (equipped or not). It takes
 * {@link #DURATION}; at its end the {@code drop} effect settles the item at the entity's position.
 */
public final class DropAction extends ItemAction {

    public static final String NAME = "drop";

    /** Seconds it takes. */
    public static final double DURATION = 0.5;

    private final Effect<HeldItemEffect.Params> drop;

    public DropAction(Effect<HeldItemEffect.Params> drop) {
        super(NAME, DURATION);
        this.drop = drop;
    }

    @Override
    void check(Item item, String holder, Actor self) {
        requireCarried(item, holder, self);
    }

    @Override
    EffectCall<?> call(String item, Actor self) {
        return drop.call(new HeldItemEffect.Params(item));
    }

    @Override
    public Description describe(Actor self) {
        return Description.setsOff(drop.name()).needing("carried-item").lasting(DURATION);
    }
}
