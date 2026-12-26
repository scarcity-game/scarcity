package com.pessimisticit.scarcity.world.model.rules;

import com.pessimisticit.scarcity.world.model.Item;
import com.pessimisticit.scarcity.world.model.item.Potion;

/**
 * {@code drink}: the creature that carries {@code item}, a potion, drinks one of it, which is gone, and what the potion
 * does ({@link Potion#draught}) is set off on the creature.
 */
public final class Drink extends HeldItemEffect {

    public static final Drink INSTANCE = new Drink();

    private Drink() {
        super(DrinkAction.NAME);
    }

    /** Who drank, and the name of what. */
    public record Result(String by, String drunk) {
    }

    @Override
    void apply(String item, String holder, EffectContext ctx) {
        Item held = ctx.peekItem(item);
        held.withoutSingle().ifPresentOrElse(left -> ctx.updateItem(item, left), () -> ctx.destroyItem(item));
        ctx.result(new Result(holder, held.name()));
        ((Potion) held).draught().on(holder).forEach(ctx::trigger);
    }
}
