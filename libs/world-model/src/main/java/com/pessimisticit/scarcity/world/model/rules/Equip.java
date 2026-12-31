package com.pessimisticit.scarcity.world.model.rules;

import com.pessimisticit.scarcity.world.model.Item;
import com.pessimisticit.scarcity.world.model.Slot;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * {@code equip}: the creature that carries {@code item} wears or wields it (docs/items.md, "Equipment"). Every
 * other item it has equipped in one of the item's slots is unequipped first, in the order it holds them (a
 * two-handed weapon takes off a sword and a shield).
 */
public final class Equip extends HeldItemEffect {

    public static final Equip INSTANCE = new Equip();

    private Equip() {
        super("equip");
    }

    /** The slots it fills, and the items it took off to fill them. */
    public record Result(List<Slot> slots, List<String> unequipped) {
    }

    @Override
    void apply(String id, String holder, EffectContext ctx) {
        ctx.result(wear(id, holder, ctx, ctx::updateItem));
    }

    /** What it does, to whatever {@code update} writes to: the area, or a copy of the items ({@link Refit}). */
    Result wear(String id, String holder, AreaView areaView, ItemUpdate update) {
        Item item = areaView.peekItem(id);
        List<String> unequipped = new ArrayList<>();
        for (String other : areaView.itemsIn(holder)) {
            Item worn = areaView.peekItem(other);
            if (!other.equals(id) && worn.equipped() && worn.sharesSlot(item)) {
                update.updateItem(other, worn.withEquipped(false));
                unequipped.add(other);
            }
        }
        update.updateItem(id, item.withEquipped(true));
        return new Result(item.slots(), unequipped);
    }

    /** {@code slots} by their names, for a message: {@code hand.main, hand.off}, or {@code none}. */
    static String names(List<Slot> slots) {
        return slots == null || slots.isEmpty() ? "none"
                : slots.stream().map(Slot::wire).collect(Collectors.joining(", "));
    }
}
