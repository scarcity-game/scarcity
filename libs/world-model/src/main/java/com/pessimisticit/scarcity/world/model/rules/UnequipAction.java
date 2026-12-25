package com.pessimisticit.scarcity.world.model.rules;

import com.pessimisticit.scarcity.world.model.InvalidAction;
import com.pessimisticit.scarcity.world.model.Item;

/**
 * {@code unequip}: takes off {@code params.item}, which the entity carries and has equipped. It takes
 * {@link #DURATION}; at its end the {@code unequip} effect marks it no longer equipped. It stays carried.
 */
public final class UnequipAction extends ItemAction {

    public static final String NAME = "unequip";

    /** Seconds it takes. */
    public static final double DURATION = 1.0;

    private final Effect<HeldItemEffect.Params> unequip;

    public UnequipAction(Effect<HeldItemEffect.Params> unequip) {
        super(NAME, DURATION);
        this.unequip = unequip;
    }

    @Override
    void check(Item item, String holder, Actor self) {
        requireCarried(item, holder, self);
        if (!item.equipped()) {
            throw new InvalidAction("item: " + item.name() + " is not equipped");
        }
    }

    @Override
    EffectCall<?> call(String item, Actor self) {
        return unequip.call(new HeldItemEffect.Params(item));
    }

    @Override
    public Description describe(Actor self) {
        return Description.setsOff(unequip.name()).needing("equipped-item").lasting(DURATION);
    }
}
