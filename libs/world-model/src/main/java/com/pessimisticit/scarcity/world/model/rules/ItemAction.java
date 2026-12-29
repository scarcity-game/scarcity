package com.pessimisticit.scarcity.world.model.rules;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.pessimisticit.scarcity.world.model.Check;
import com.pessimisticit.scarcity.world.model.InvalidAction;
import com.pessimisticit.scarcity.world.model.Item;
import com.pessimisticit.scarcity.world.model.Timing;
import java.util.List;

/**
 * An action on one item, {@code params.item} (docs/action-types.md: {@code pick-up}, {@code drop}, {@code equip},
 * {@code unequip}, {@code drink}): it takes a fixed time, and at its start or its end, as its {@link Timing} says,
 * triggers one effect on the item. A subclass says what makes it valid and which effect it triggers.
 */
abstract class ItemAction implements Action<ItemAction.Params> {

    private final String name;
    private final double duration;
    private final Timing timing;

    /** One that triggers its effect at its end. */
    ItemAction(String name, double duration) {
        this(name, duration, Timing.END);
    }

    ItemAction(String name, double duration, Timing timing) {
        this.name = name;
        this.duration = duration;
        this.timing = timing;
    }

    /** The item, by id. */
    public record Params(@JsonProperty(required = true) String item) {
        public Params {
            Check.of("item").text(item);
        }
    }

    /** The checks beyond the item existing in the area; {@code holder} is the entity that holds it. */
    abstract void check(Item item, String holder, Actor self);

    /** The effect it triggers. */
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
        return timing;
    }

    @Override
    public final double duration(Params params, Actor self) {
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
    public final List<EffectCall<?>> onStart(Params params, Actor self) {
        return timing == Timing.START ? List.of(call(params.item(), self)) : List.of();
    }

    @Override
    public final List<EffectCall<?>> onEnd(Params params, Actor self) {
        return timing == Timing.END ? List.of(call(params.item(), self)) : List.of();
    }

    /** What it carries; an action on something else says so. */
    @Override
    public List<Params> choices(Actor self) {
        return self.areaView().itemsIn(self.id()).stream().map(Params::new).toList();
    }

    /** That {@code self} holds the item. */
    final void requireCarried(Item item, String holder, Actor self) {
        if (!holder.equals(self.id())) {
            throw new InvalidAction("item: " + item.name() + " is not carried by it, but in " + holder);
        }
    }
}
