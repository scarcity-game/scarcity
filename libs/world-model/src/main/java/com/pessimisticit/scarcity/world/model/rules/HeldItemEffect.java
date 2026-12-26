package com.pessimisticit.scarcity.world.model.rules;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.pessimisticit.scarcity.world.model.Check;
import java.util.Optional;

/**
 * An effect on one item a creature holds, {@code params.item} ({@code drop}, {@code equip}, {@code unequip}):
 * an item that is gone is skipped, and the entry is an {@code item} message, at the played level when a user plays
 * the holder. A subclass says what it does to the item.
 */
abstract class HeldItemEffect implements Effect<HeldItemEffect.Params> {

    private final String name;

    HeldItemEffect(String name) {
        this.name = name;
    }

    /** The item, by id. */
    public record Params(@JsonProperty(required = true) String item) {
        public Params {
            Check.of("item").text(item);
        }
    }

    /** Nothing was done: the item is {@code gone}. */
    public record Skipped(String skipped) {
    }

    /** What it does to {@code item}, which {@code holder} holds. */
    abstract void apply(String item, String holder, EffectContext ctx);

    @Override
    public final String name() {
        return name;
    }

    @Override
    public final Class<Params> params() {
        return Params.class;
    }

    @Override
    public final LogTag logTag(Params params, AreaView areaView, String source) {
        return MessageType.ITEM.involving(areaView, areaView.holderOf(params.item()).orElse(null));
    }

    @Override
    public final void run(Params params, EffectContext ctx) {
        Optional<String> holder = ctx.holderOf(params.item());
        if (holder.isEmpty()) {
            ctx.result(new Skipped("gone"));
            return;
        }
        apply(params.item(), holder.get(), ctx);
    }
}
