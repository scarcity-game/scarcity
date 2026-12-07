package com.pessimisticit.scarcity.world.model.rules;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.pessimisticit.scarcity.world.model.Check;
import com.pessimisticit.scarcity.world.model.Item;
import java.util.Optional;

/**
 * {@code take}: moves {@code item} from the stash it lies in to {@code by}, which carries it from then on
 * (docs/resources.md, "Items and stashes"). The item leaves the stash (a stash left empty goes with it), then
 * {@code stack}s onto a like item {@code by} carries ({@link Item#likes}), or is made in {@code by} by
 * {@code create-item}, with a new id. An item that is gone (someone took it first), or a taker that is, is skipped.
 */
public final class Take implements Effect<Take.Params> {

    private final Effect<CreateItem.Params> createItem;
    private final Effect<Stack.Params> stack;

    public Take(Effect<CreateItem.Params> createItem, Effect<Stack.Params> stack) {
        this.createItem = createItem;
        this.stack = stack;
    }

    public record Params(@JsonProperty(required = true) String item, @JsonProperty(required = true) String by) {
        public Params {
            Check.text(item, "item");
            Check.text(by, "by");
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
        Item item = ctx.peekItem(params.item()).unstored();
        ctx.destroyItem(params.item());
        ctx.result(new Result(from.get()));
        Optional<String> like = ctx.itemsIn(params.by()).stream()
                .filter(id -> ctx.peekItem(id).likes(item))
                .findFirst();
        if (like.isPresent()) {
            ctx.trigger(stack.call(new Stack.Params(like.get(), item)));
        } else {
            ctx.trigger(createItem.call(new CreateItem.Params(params.by(), item)));
        }
    }
}
