package com.pessimisticit.scarcity.world.model.rules;

import com.pessimisticit.scarcity.world.model.Item;
import com.pessimisticit.scarcity.world.model.Position;
import java.util.List;

/**
 * {@code drop}: {@code item} leaves the creature that carries it, no longer equipped, and {@code settle}s at its
 * position, as {@link Item#putDown} (docs/items.md, "Items and stashes"), where it joins a stash with a new id or
 * stacks.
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
        settle(ctx, ctx.peek(holder).position(), item, true);
    }

    /**
     * Takes each of {@code items} from {@code holder} and settles it, unequipped, at the holder's position: a
     * {@code drop}, and what a dead creature leaves of what it carried ({@code die}).
     */
    void dropAll(EffectContext ctx, String holder, List<String> items) {
        Position at = ctx.peek(holder).position();
        for (String id : items) {
            settle(ctx, at, id, false);
        }
    }

    private void settle(EffectContext ctx, Position at, String id, boolean putDown) {
        Item item = ctx.peekItem(id).withEquipped(false).withPutDown(putDown).unstored();
        ctx.destroyItem(id);
        ctx.trigger(settle.call(new Settle.Params(at, item)));
    }
}
