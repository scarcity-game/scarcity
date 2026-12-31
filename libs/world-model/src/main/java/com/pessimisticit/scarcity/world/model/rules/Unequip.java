package com.pessimisticit.scarcity.world.model.rules;


/**
 * {@code unequip}: the creature that carries {@code item} takes it off; it stays carried (docs/items.md,
 * "Equipment").
 */
public final class Unequip extends HeldItemEffect {

    public static final Unequip INSTANCE = new Unequip();

    private Unequip() {
        super("unequip");
    }

    @Override
    void apply(String item, String holder, EffectContext ctx) {
        takeOff(item, ctx, ctx::updateItem);
    }

    /** What it does, to whatever {@code update} writes to: the area, or a copy of the items ({@link Refit}). */
    void takeOff(String item, AreaView areaView, ItemUpdate update) {
        update.updateItem(item, areaView.peekItem(item).withEquipped(false));
    }
}
