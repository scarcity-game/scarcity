package com.pessimisticit.scarcity.codex.effect;

import com.pessimisticit.scarcity.world.model.Amount;
import com.pessimisticit.scarcity.world.model.Capacity;
import com.pessimisticit.scarcity.world.model.Enchantment;
import com.pessimisticit.scarcity.world.model.Enchantment.Charges;
import com.pessimisticit.scarcity.world.model.Slot;
import com.pessimisticit.scarcity.world.model.Uses;
import com.pessimisticit.scarcity.world.model.rules.EnchantmentKind;
import com.pessimisticit.scarcity.world.model.rules.Rarity;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Every kind of enchantment an item may be found with (docs/items.md, "Enchantments"): what the potion of the same name
 * does ({@link Effects}), but weaker, as it never ends. A new kind is one constant here, listed in {@link #all}.
 */
public final class Enchantments {

    private static final int LEVELS = 5;

    /** 0.1% of max hp a second a level, blows or not: level 3 is about what a new character regains by itself. */
    private static final EnchantmentKind REGENERATION = new EnchantmentKind(Rarity.UNCOMMON,
            Set.of(Slot.RING, Slot.NECK, Slot.BODY), LEVELS,
            level -> Enchantment.mending("regeneration", level, Amount.share(0.001 * level)));

    /** A strike a level hits every enemy in reach, and a minute brings them all back. */
    private static final EnchantmentKind CLEAVING = new EnchantmentKind(Rarity.COMMON, Set.of(Slot.HAND_MAIN), LEVELS,
            level -> Enchantment.charged("cleaving", level,
                    new Charges(Uses.Use.CLEAVE, Amount.flat(level), 60.0)));

    /**
     * A blow a level that would hit misses, and three minutes bring them all back. One halves what a fight at level 15
     * costs, so there is little of it.
     */
    private static final EnchantmentKind DODGING = new EnchantmentKind(Rarity.RARE,
            Set.of(Slot.RING, Slot.CLOAK, Slot.LEGS), 2,
            level -> Enchantment.charged("dodging", level,
                    new Charges(Uses.Use.DODGE, Amount.flat(level), 180.0)));

    /** Takes damage of 4% of max hp a level, and three minutes bring it all back. */
    private static final EnchantmentKind STONE_SHELL = new EnchantmentKind(Rarity.COMMON,
            Set.of(Slot.BODY, Slot.HAND_OFF, Slot.LEGS, Slot.BARDING, Slot.BRACELET), LEVELS,
            level -> Enchantment.charged("stone-shell", level,
                    new Charges(Uses.Use.ABSORB, Amount.share(0.04 * level), 180.0)));

    private static final EnchantmentKind ACCURACY = new EnchantmentKind(Rarity.COMMON,
            Set.of(Slot.HAND_MAIN, Slot.RING, Slot.HANDS), LEVELS, changing("accuracy", Capacity.ACCURACY, 1.08));

    private static final EnchantmentKind STRENGTH = new EnchantmentKind(Rarity.COMMON,
            Set.of(Slot.HANDS, Slot.RING, Slot.BRACELET), LEVELS, changing("strength", Capacity.STRENGTH, 1.08));

    /** It makes blows quicker too, so there is little of it. */
    private static final EnchantmentKind SPEED = new EnchantmentKind(Rarity.UNCOMMON, Set.of(Slot.BOOTS), LEVELS,
            changing("speed", Capacity.SPEED, 1.04));

    private static final EnchantmentKind STEALTH = new EnchantmentKind(Rarity.COMMON,
            Set.of(Slot.CLOAK, Slot.BOOTS), LEVELS, changing("stealth", Capacity.STEP_NOISE, 0.75));

    private static final EnchantmentKind KEEN_EARS = new EnchantmentKind(Rarity.COMMON,
            Set.of(Slot.HEAD, Slot.NECK), LEVELS, changing("keen-ears", Capacity.HEARING, 1.4));

    private static final EnchantmentKind EAGLE_EYES = new EnchantmentKind(Rarity.COMMON,
            Set.of(Slot.HEAD, Slot.NECK), LEVELS, changing("eagle-eyes", Capacity.VISION, 1.08));

    /** All of them, in the order a draw over them uses. */
    public List<EnchantmentKind> all() {
        return List.of(REGENERATION, CLEAVING, DODGING, STONE_SHELL, ACCURACY, STRENGTH, SPEED, STEALTH, KEEN_EARS,
                EAGLE_EYES);
    }

    /** {@code name}, which multiplies {@code capacity} by {@code factor} for each level. */
    private static EnchantmentKind.OfLevel changing(String name, Capacity capacity, double factor) {
        return level -> Enchantment.changing(name, level, Map.of(capacity, Math.pow(factor, level)));
    }
}
