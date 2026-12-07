package com.pessimisticit.scarcity.world.model.rules;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.pessimisticit.scarcity.world.model.Check;
import com.pessimisticit.scarcity.world.model.Corpse;
import com.pessimisticit.scarcity.world.model.Creature;
import com.pessimisticit.scarcity.world.model.Entity;

/**
 * {@code die}: {@code target} is dead (its hp reached 0). What it carries is dropped at its position, each item
 * taken from it and {@code settle}d, unequipped, after this effect; then it is destroyed, an action it has in
 * progress cancelled, and if it had a body it leaves a {@link Corpse} at its position, whose first
 * wait is drawn and whose {@code age} is started ({@link Age#start}). A target that is gone is
 * skipped.
 */
public final class Die implements Effect<Die.Params> {

    /** Wired to the standard {@code settle}, for rules that take it without the catalogue ({@link Damage#INSTANCE}). */
    public static final Die INSTANCE = new Die(new Settle(CreateItem.INSTANCE, Stack.INSTANCE));

    private final Effect<Settle.Params> settle;

    public Die(Effect<Settle.Params> settle) {
        this.settle = settle;
    }

    public record Params(@JsonProperty(required = true) String target) {
        public Params {
            Check.text(target, "target");
        }
    }

    /** {@code corpse} is null when the dead had no body; {@code lasts} is how long (s) it stays fresh. */
    public record Result(String corpse, Double lasts) {
    }

    /** The result when there was nothing to kill. */
    public record Skipped(String skipped) {
    }

    @Override
    public String name() {
        return "die";
    }

    @Override
    public Class<Params> params() {
        return Params.class;
    }

    @Override
    public LogTag logTag(Params params, AreaView areaView, String source) {
        if (!areaView.exists(params.target())) {
            return MessageType.EVENT.tag();
        }
        return MessageType.DEATH.involving(areaView, params.target());
    }

    @Override
    public void run(Params params, EffectContext ctx) {
        String id = params.target();
        if (!ctx.exists(id)) {
            ctx.result(new Skipped("gone"));
            return;
        }
        Entity dead = ctx.peek(id);
        Drop.dropAll(ctx, id, ctx.itemsIn(id), settle);
        ctx.destroy(id);
        if (!(dead instanceof Creature creature) || creature.body() == null) {
            ctx.result(new Result(null, null));
            return;
        }
        String corpse = ctx.create(ctx.areaId(), Corpse.of(creature));
        Double wait = Ageing.of(Corpse.FRESH).map(a -> Age.start(ctx, corpse, a)).orElse(null);
        ctx.result(new Result(corpse, wait));
    }
}
