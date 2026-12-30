package com.pessimisticit.scarcity.world.model.rules;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.pessimisticit.scarcity.world.model.Check;
import com.pessimisticit.scarcity.world.model.Item;
import java.util.Optional;

/**
 * {@code take}: moves {@code item} from the stash it lies in to {@code by}, which carries it from then on
 * (docs/items.md, "Items and stashes"). The item leaves the stash (a stash left empty goes with it), then
 * {@code stack}s onto a like item {@code by} carries ({@link Item#likes}), or is made in {@code by} by
 * {@code create-item}, with a new id. An item that is gone (someone took it first), or a taker that is, is skipped.
 */
public final class Take implements Effect<Take.Params> {

    private final Stow stow;

    public Take(Effect<CreateItem.Params> createItem, Effect<Stack.Params> stack) {
        this.stow = new Stow(createItem, stack);
    }

    public record Params(@JsonProperty(required = true) String item, @JsonProperty(required = true) String by) {
        public Params {
            Check.of("item").text(item);
            Check.of("by").text(by);
        }
    }

    /** The stash it was taken from. */
    public record Result(String from) {
    }

    /** Nothing was taken: the item or the taker is {@code gone}. */
    public record Skipped(String skipped) {
    }

    @Override
    public String name() {
        return "take";
    }

    @Override
    public Class<Params> params() {
        return Params.class;
    }

    @Override
    public LogTag logTag(Params params, AreaView areaView, String source) {
        return MessageType.ITEM.involving(areaView, params.by());
    }

    @Override
    public void run(Params params, EffectContext ctx) {
        Optional<String> from = ctx.holderOf(params.item());
        if (from.isEmpty() || !ctx.exists(params.by())) {
            ctx.result(new Skipped("gone"));
            return;
        }
        Item item = ctx.peekItem(params.item()).withPutDown(false).unstored();
        ctx.destroyItem(params.item());
        ctx.result(new Result(from.get()));
        stow.into(ctx, params.by(), item);
    }
}
