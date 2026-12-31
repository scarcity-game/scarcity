package com.pessimisticit.scarcity.codex.effect;

import com.pessimisticit.scarcity.codex.item.ItemList;
import com.pessimisticit.scarcity.world.model.Amount;
import com.pessimisticit.scarcity.world.model.Capacity;
import com.pessimisticit.scarcity.world.model.Enchantment;
import com.pessimisticit.scarcity.world.model.Enchantment.Charges;
import com.pessimisticit.scarcity.world.model.Progression;
import com.pessimisticit.scarcity.world.model.Slot;
import com.pessimisticit.scarcity.world.model.Uses;
import com.pessimisticit.scarcity.world.model.item.Weapon;
import com.pessimisticit.scarcity.world.model.rules.EnchantmentKind;
import com.pessimisticit.scarcity.world.model.rules.Hearing;
import com.pessimisticit.scarcity.world.model.rules.Rarity;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

/**
 * Every kind of enchantment an item may be found with (docs/items.md, "Enchantments"): one for each attribute and each
 * skill, what the potion of the same name does ({@link Effects}) but weaker, as it never ends, and an amulet's answers
 * to damage. A new kind is one constant here, listed in {@link #all}; a new weapon's skill has one by itself.
 */
public final class Enchantments {

    private static final int LEVELS = 5;

    /** The seconds in which what is used up comes back: several times in a long fight. */
    private static final double REFILL = 20.0;

    /** The levels of a skill that each level of its enchantment adds. */
    private static final double SKILL_LEVELS = 1.0;

    /** 0.5% of max hp a second a level: at level 1 twice what one regains by oneself. */
    private static final EnchantmentKind REGENERATION = new EnchantmentKind(Rarity.UNCOMMON,
            Set.of(Slot.RING, Slot.BODY), LEVELS,
            level -> Enchantment.mending("regeneration", level, Amount.share(0.005 * level)));

    /** A strike a level hits every enemy in reach. */
    private static final EnchantmentKind CLEAVING = new EnchantmentKind(Rarity.COMMON, Set.of(Slot.HAND_MAIN), LEVELS,
            level -> Enchantment.charged("cleaving", level,
                    new Charges(Uses.Use.CLEAVE, Amount.flat(level), REFILL)));

    /** A blow a level that would hit misses. One saves 25 to 40% of what a fight costs, so there is little of it. */
    private static final EnchantmentKind DODGING = new EnchantmentKind(Rarity.RARE,
            Set.of(Slot.RING, Slot.CLOAK, Slot.LEGS), 2,
            level -> Enchantment.charged("dodging", level,
                    new Charges(Uses.Use.DODGE, Amount.flat(level), REFILL)));

    /** Takes damage of 2% of max hp a level. */
    private static final EnchantmentKind STONE_SHELL = new EnchantmentKind(Rarity.COMMON,
            Set.of(Slot.BODY, Slot.HAND_OFF, Slot.LEGS, Slot.BARDING, Slot.BRACELET), LEVELS,
            level -> Enchantment.charged("stone-shell", level,
                    new Charges(Uses.Use.ABSORB, Amount.share(0.02 * level), REFILL)));

    private static final EnchantmentKind ACCURACY = new EnchantmentKind(Rarity.COMMON,
            Set.of(Slot.HAND_MAIN, Slot.RING, Slot.HANDS), LEVELS, changing("accuracy", Capacity.ACCURACY, 1.08));

    private static final EnchantmentKind EVASION = new EnchantmentKind(Rarity.COMMON,
            Set.of(Slot.RING, Slot.BODY, Slot.CLOAK, Slot.LEGS, Slot.HAND_OFF), LEVELS,
            changing("evasion", Capacity.EVASION, 1.06));

    /** Armour against every type of damage: 1.5 a level. */
    private static final EnchantmentKind MITIGATION = new EnchantmentKind(Rarity.COMMON,
            Set.of(Slot.RING, Slot.BODY, Slot.HEAD, Slot.HANDS, Slot.LEGS, Slot.HAND_OFF, Slot.BARDING), LEVELS,
            level -> Enchantment.changing("mitigation", level, Map.of(Capacity.MITIGATION, 1.5 * level)));

    private static final EnchantmentKind STRENGTH = new EnchantmentKind(Rarity.COMMON,
            Set.of(Slot.HANDS, Slot.RING, Slot.BRACELET), LEVELS, changing("strength", Capacity.STRENGTH, 1.08));

    private static final EnchantmentKind DEXTERITY = new EnchantmentKind(Rarity.COMMON,
            Set.of(Slot.HANDS, Slot.RING, Slot.BOOTS), LEVELS, changing("dexterity", Capacity.DEXTERITY, 1.08));

    private static final EnchantmentKind INTELLIGENCE = new EnchantmentKind(Rarity.COMMON,
            Set.of(Slot.HEAD, Slot.RING), LEVELS, changing("intelligence", Capacity.INTELLIGENCE, 1.08));

    /** It makes blows quicker too, so there is little of it. */
    private static final EnchantmentKind SPEED = new EnchantmentKind(Rarity.UNCOMMON, Set.of(Slot.BOOTS), LEVELS,
            changing("speed", Capacity.SPEED, 1.04));

    private static final EnchantmentKind STEALTH = new EnchantmentKind(Rarity.COMMON,
            Set.of(Slot.CLOAK, Slot.BOOTS), LEVELS, changing("stealth", Capacity.STEP_NOISE, 0.75));

    private static final EnchantmentKind KEEN_EARS = new EnchantmentKind(Rarity.COMMON,
            Set.of(Slot.HEAD), LEVELS, changing("keen-ears", Capacity.HEARING, 1.4));

    private static final EnchantmentKind EAGLE_EYES = new EnchantmentKind(Rarity.COMMON,
            Set.of(Slot.HEAD), LEVELS, changing("eagle-eyes", Capacity.VISION, 1.08));

    /** Only an amulet's enchantment answers damage (docs/items.md, "Enchantments"). */
    private static final EnchantmentKind SWING_BACK =
            answering(Rarity.UNCOMMON, "swing-back", Uses.Use.SWING_BACK, 60.0);

    private static final EnchantmentKind SAVE_SOUL = answering(Rarity.RARE, "save-soul", Uses.Use.SAVE_SOUL, 600.0);

    /** All of them, in the order a draw over them uses. */
    public List<EnchantmentKind> all() {
        return Stream.of(Stream.of(REGENERATION, CLEAVING, DODGING, STONE_SHELL, ACCURACY, EVASION, MITIGATION,
                STRENGTH, DEXTERITY, INTELLIGENCE, SPEED, STEALTH, KEEN_EARS, EAGLE_EYES, SWING_BACK, SAVE_SOUL),
                defending(), attacking())
                .flatMap(kinds -> kinds).toList();
    }

    /** The skills of keeping alive. */
    private static Stream<EnchantmentKind> defending() {
        return Stream.of(teaching(Rarity.UNCOMMON, Set.of(Slot.BOOTS, Slot.LEGS, Slot.RING), "dodging"),
                teaching(Rarity.UNCOMMON, Set.of(Slot.BODY, Slot.HEAD, Slot.LEGS), "armour"),
                teaching(Rarity.UNCOMMON, Set.of(Slot.HAND_OFF), "shields"),
                teaching(Rarity.UNCOMMON, Set.of(Slot.BODY, Slot.BRACELET), Progression.TOUGHNESS),
                teaching(Rarity.UNCOMMON, Set.of(Slot.HEAD), Hearing.LISTENING));
    }

    /** The skill of every kind of weapon, of bare hands and of throwing. There are many, so each is rare. */
    private static Stream<EnchantmentKind> attacking() {
        return Stream.concat(new ItemList().all().stream().filter(Weapon.class::isInstance)
                        .map(weapon -> ((Weapon) weapon).weapon().skill()), Stream.of("unarmed", "throwing"))
                .distinct().sorted()
                .map(skill -> teaching(Rarity.RARE, Set.of(Slot.RING, Slot.HANDS, Slot.BRACELET), skill));
    }

    /** An amulet's {@code name}: one {@code use}, back in {@code refill} seconds. */
    private static EnchantmentKind answering(Rarity rarity, String name, Uses.Use use, double refill) {
        return new EnchantmentKind(rarity, Set.of(Slot.NECK), 1,
                level -> Enchantment.charged(name, level, new Charges(use, Amount.flat(1), refill)));
    }

    private static EnchantmentKind teaching(Rarity rarity, Set<Slot> slots, String skill) {
        return new EnchantmentKind(rarity, slots, LEVELS,
                level -> Enchantment.teaching(skill + "-skill", level, skill, SKILL_LEVELS * level));
    }

    /** {@code name}, which multiplies {@code capacity} by {@code factor} for each level. */
    private static EnchantmentKind.OfLevel changing(String name, Capacity capacity, double factor) {
        return level -> Enchantment.changing(name, level, Map.of(capacity, Math.pow(factor, level)));
    }
}
