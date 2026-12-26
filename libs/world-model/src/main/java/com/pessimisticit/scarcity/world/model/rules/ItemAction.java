package com.pessimisticit.scarcity.world.model.rules;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.pessimisticit.scarcity.world.model.Check;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.InvalidAction;
import com.pessimisticit.scarcity.world.model.Item;
import com.pessimisticit.scarcity.world.model.Timing;
import java.util.List;

/**
 * An action on one item, {@code params.item} (docs/action-types.md: {@code pick-up}, {@code drop}, {@code equip},
 * {@code unequip}): it takes a fixed time, and at its end triggers one effect on the item. A subclass says what
 * makes it valid and which effect it triggers.
 */
abstract class ItemAction implements Action<ItemAction.Params> {

    private final String name;
    private final double duration;

    ItemAction(String name, double duration) {
        this.name = name;
        this.duration = duration;
    }

    /** The item, by id. */
    public record Params(@JsonProperty(required = true) String item) {
        public Params {
            Check.of("item").text(item);
        }
    }

    /** The checks beyond the item existing in the area; {@code holder} is the entity that holds it. */
    abstract void check(Item item, String holder, Actor self);

    /** The effect it triggers at its end. */
    abstract EffectCall<?> call(String item, Actor self);

    @Override
    public final String name() {
        return name;
    }

    @Override
    public final Class<Params> params() {
        return Params.class;
    }

    @Override
    public final Timing timing() {
        return Timing.END;
    }

    @Override
    public final double duration(Params params, Entity self) {
        return duration;
    }

    @Override
    public final LogTag logTag(Params params, String self, AreaView areaView) {
        return MessageType.ITEM.involving(areaView, self);
    }

    @Override
    public final void validate(Params params, Actor self) {
        AreaView view = self.areaView();
        Item item = view.items().get(params.item());
        String holder = item == null ? null : view.holderOf(params.item()).orElse(null);
        if (holder == null) {
            throw new InvalidAction("item: no item " + params.item() + " in this area");
        }
        check(item, holder, self);
    }

    @Override
    public final List<EffectCall<?>> onEnd(Params params, Actor self) {
        return List.of(call(params.item(), self));
    }

    /** That {@code self} holds the item. */
    final void requireCarried(Item item, String holder, Actor self) {
        if (!holder.equals(self.id())) {
            throw new InvalidAction("item: " + item.name() + " is not carried by it, but in " + holder);
        }
    }
}
