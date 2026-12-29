package com.pessimisticit.scarcity.world.model.rules;

import com.pessimisticit.scarcity.world.model.Check;
import com.pessimisticit.scarcity.world.model.Enchantment;
import com.pessimisticit.scarcity.world.model.Slot;
import com.pessimisticit.scarcity.world.model.item.Equippable;
import java.util.Set;

/**
 * A kind of enchantment that items are found with (docs/items.md, "Enchantments"): content, one for each kind.
 *
 * @param rarity how rare it is among those that fit an item
 * @param slots what it may be on: items whose first slot is one of these, so a weapon by {@code hand.main} and a shield
 * by {@code hand.off}
 * @param levels how many levels it comes in, from 1
 * @param enchantmentOf what it is at each level
 */
public record EnchantmentKind(Rarity rarity, Set<Slot> slots, int levels, OfLevel enchantmentOf) {

    public EnchantmentKind {
        Check.of("rarity").required(rarity);
        slots = Set.copyOf(slots);
        Check.of("levels").positive(levels);
        Check.of("enchantmentOf").required(enchantmentOf);
    }

    /** What a kind does by its level. */
    @FunctionalInterface
    public interface OfLevel {

        /** At {@code level}, 1 to {@link EnchantmentKind#levels}. */
        Enchantment at(int level);
    }

    /** Whether {@code item} may have it. */
    public boolean fits(Equippable item) {
        return slots.contains(item.slots().getFirst());
    }
}
