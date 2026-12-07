package com.pessimisticit.scarcity.world.model.rules;

import com.pessimisticit.scarcity.world.model.Item;
import com.pessimisticit.scarcity.world.model.Position;
import java.util.List;

/**
 * {@code drop}: {@code item} leaves the creature that carries it, no longer equipped, and {@code settle}s at its
 * position (docs/resources.md, "Items and stashes"), where it joins a stash with a new id or stacks.
 */
public final class Drop extends HeldItemEffect {

    private final Effect<Settle.Params> settle;

    public Drop(Effect<Settle.Params> settle) {
        super("drop");
        this.settle = settle;
    }

    /** The creature that carried it. */
    public record Result(String from) {
    }

    @Override
    void apply(String item, String holder, EffectContext ctx) {
        ctx.result(new Result(holder));
        dropAll(ctx, holder, List.of(item), settle);
    }

    /**
     * Takes each of {@code items} from {@code holder} and settles it, unequipped, at the holder's position: a
     * {@code drop}, and what a dead creature leaves of what it carried ({@code die}).
     */
    static void dropAll(EffectContext ctx, String holder, List<String> items, Effect<Settle.Params> settle) {
        Position at = ctx.peek(holder).position();
        for (String id : items) {
            Item item = ctx.peekItem(id).withEquipped(false).unstored();
            ctx.destroyItem(id);
            ctx.trigger(settle.call(new Settle.Params(at, item)));
        }
    }
}
