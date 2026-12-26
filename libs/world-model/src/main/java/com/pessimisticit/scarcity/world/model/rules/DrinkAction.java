package com.pessimisticit.scarcity.world.model.rules;

import com.pessimisticit.scarcity.world.model.ActionSpec;
import com.pessimisticit.scarcity.world.model.InvalidAction;
import com.pessimisticit.scarcity.world.model.Item;
import com.pessimisticit.scarcity.world.model.Timing;
import com.pessimisticit.scarcity.world.model.WorldJson;
import com.pessimisticit.scarcity.world.model.item.Potion;

/**
 * {@code drink}: drinks one of {@code params.item}, a potion the entity carries, which is what lets it
 * ({@link Item#offered}). It takes {@link #DURATION} and works at its start, so a blow can't stop it. Quiet: it makes
 * no noise.
 */
public final class DrinkAction extends ItemAction {

    public static final String NAME = "drink";

    /** Seconds it takes. */
    public static final double DURATION = 1.0;

    private final Effect<HeldItemEffect.Params> drink;

    public DrinkAction(Effect<HeldItemEffect.Params> drink) {
        super(NAME, DURATION, Timing.START);
        this.drink = drink;
    }

    /** The spec of drinking one of {@code item}, which needs no collaborators: what a controller sends. */
    public static ActionSpec specFor(String item) {
        return new ActionSpec(NAME, WorldJson.MODEL.toObject(new Params(item)));
    }

    @Override
    void check(Item item, String holder, Actor self) {
        requireCarried(item, holder, self);
        if (!(item instanceof Potion)) {
            throw new InvalidAction("item: " + item.name() + " is no potion");
        }
    }

    @Override
    EffectCall<?> call(String item, Actor self) {
        return drink.call(new HeldItemEffect.Params(item));
    }

    @Override
    public Description describe(Actor self) {
        return Description.setsOff(drink.name()).needing("carried-potion").lasting(DURATION);
    }
}
