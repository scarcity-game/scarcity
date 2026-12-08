package com.pessimisticit.scarcity.world.model.rules;

import com.pessimisticit.scarcity.world.model.Item;
import java.util.Optional;

/**
 * Puts a typed item without an id into a holder (a stash or a creature): it {@code stack}s onto a like item there
 * ({@link Item#likes}), or is made there by {@code create-item}. What {@code settle} and {@code take} end with.
 */
record Stow(Effect<CreateItem.Params> createItem, Effect<Stack.Params> stack) {

    void into(EffectContext ctx, String holder, Item item) {
        Optional<String> like = ctx.itemsIn(holder).stream()
                .filter(id -> ctx.peekItem(id).likes(item))
                .findFirst();
        if (like.isPresent()) {
            ctx.trigger(stack.call(new Stack.Params(like.get(), item)));
        } else {
            ctx.trigger(createItem.call(new CreateItem.Params(holder, item)));
        }
    }
}
