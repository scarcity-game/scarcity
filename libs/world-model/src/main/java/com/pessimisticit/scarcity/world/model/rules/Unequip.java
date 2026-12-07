package com.pessimisticit.scarcity.world.model.rules;

/**
 * {@code unequip}: the creature that carries {@code item} takes it off; it stays carried (docs/resources.md,
 * "Equipment").
 */
public final class Unequip extends HeldItemEffect {

    public static final Unequip INSTANCE = new Unequip();

    private Unequip() {
        super("unequip");
    }

    @Override
    void apply(String item, String holder, EffectContext ctx) {
        ctx.updateItem(item, ctx.peekItem(item).withEquipped(false));
    }
}
