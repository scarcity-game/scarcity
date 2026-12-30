package com.pessimisticit.scarcity.world.model.rules;

import com.pessimisticit.scarcity.world.model.ActionSpec;
import com.pessimisticit.scarcity.world.model.Creature;
import com.pessimisticit.scarcity.world.model.InvalidAction;
import com.pessimisticit.scarcity.world.model.Item;
import com.pessimisticit.scarcity.world.model.WorldJson;

/**
 * {@code equip}: wears or wields {@code params.item}, which the entity carries, isn't wearing yet, and has slots
 * the entity's category has every one of (docs/items.md, "Equipment"). It takes {@link #DURATION}; at its end
 * the {@code equip} effect marks it equipped, and unequips whatever was in its slots.
 */
public final class EquipAction extends ItemAction {

    public static final String NAME = "equip";

    /** Seconds it takes. */
    public static final double DURATION = 1.0;

    private final Effect<HeldItemEffect.Params> equip;

    public EquipAction(Effect<HeldItemEffect.Params> equip) {
        super(NAME, DURATION);
        this.equip = equip;
    }

    /** The spec of equipping {@code item}, which needs no collaborators: what a controller sends. */
    public static ActionSpec specFor(String item) {
        return new ActionSpec(NAME, WorldJson.MODEL.toObject(new Params(item)));
    }

    @Override
    void check(Item item, String holder, Actor self) {
        requireCarried(item, holder, self);
        if (item.slots().isEmpty()) {
            throw new InvalidAction("item: " + item.name() + " can't be equipped");
        }
        if (item.equipped()) {
            throw new InvalidAction("item: " + item.name() + " is equipped already");
        }
        if (!(self.entity() instanceof Creature creature) || !creature.fits(item.slots())) {
            throw new InvalidAction("item: " + item.name() + " needs " + Equip.names(item.slots())
                    + ", and its body has "
                    + Equip.names(self.entity() instanceof Creature body ? body.slots() : null));
        }
    }

    @Override
    EffectCall<?> call(String item, Actor self) {
        return equip.call(new HeldItemEffect.Params(item));
    }

    @Override
    public Description describe(Actor self) {
        return Description.setsOff(equip.name()).needing("wearable-item").lasting(DURATION);
    }
}
