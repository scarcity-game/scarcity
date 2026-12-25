package com.pessimisticit.scarcity.world.model.rules;

import com.pessimisticit.scarcity.world.model.Creature;

/**
 * An effect on one creature's own state: one that is gone is skipped, and the creature is brought up to date
 * ({@link Creature#asOf}) before it changes. A subclass says what changes.
 */
abstract class CreatureEffect<P extends Record & CreatureEffect.OnCreature> implements Effect<P> {

    private final String name;
    private final Class<P> params;
    private final MessageType messageType;

    CreatureEffect(String name, Class<P> params, MessageType messageType) {
        this.name = name;
        this.params = params;
        this.messageType = messageType;
    }

    /** Params that name the creature. */
    interface OnCreature {
        String entity();
    }

    /** Nothing was done, and why: the creature is {@code gone}, or has nothing of what would change. */
    public record Skipped(String skipped) {
    }

    /** What it does to {@code creature}, of id {@code id}, as it is now; it sets the result. */
    abstract void apply(P effectParams, String id, Creature creatureNow, EffectContext ctx);

    @Override
    public final String name() {
        return name;
    }

    @Override
    public final Class<P> params() {
        return params;
    }

    @Override
    public final LogTag logTag(P effectParams, AreaView areaView, String source) {
        return messageType.involving(areaView, effectParams.entity());
    }

    @Override
    public final void run(P effectParams, EffectContext ctx) {
        String id = effectParams.entity();
        if (ctx.exists(id) && ctx.peek(id).asOf(ctx.time()) instanceof Creature now) {
            apply(effectParams, id, now, ctx);
        } else {
            ctx.result(new Skipped("gone"));
        }
    }
}
