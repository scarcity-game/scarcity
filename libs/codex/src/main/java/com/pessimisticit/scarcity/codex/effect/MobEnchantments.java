package com.pessimisticit.scarcity.codex.effect;

import com.pessimisticit.scarcity.world.model.Amount;
import com.pessimisticit.scarcity.world.model.Capacity;
import com.pessimisticit.scarcity.world.model.Enchantment;
import com.pessimisticit.scarcity.world.model.Enchantment.Charges;
import com.pessimisticit.scarcity.world.model.Uses;
import com.pessimisticit.scarcity.world.model.mob.MobEnchantment;
import com.pessimisticit.scarcity.world.model.rules.Rarity;
import java.util.List;
import java.util.Map;

/**
 * Every kind of enchantment a mob may have of its own (docs/creatures.md, "Variants"). Unlike an item's it is strong
 * enough to notice, and comes in one strength. A new kind is one line here; {@code libs/combat-sim}'s floors.md says
 * what its {@code worth} should be.
 */
public final class MobEnchantments {

    private static final double REFILL = 20.0;

    /** All of them, in the order a draw over them uses. */
    public List<MobEnchantment> all() {
        return List.of(
                changing("quick", Rarity.COMMON, Map.of(Capacity.SPEED, 1.35), 1.3),
                changing("weakened", Rarity.COMMON, Map.of(Capacity.STRENGTH, 0.5, Capacity.ACCURACY, 0.8), 0.57),
                changing("strong-armed", Rarity.COMMON, Map.of(Capacity.STRENGTH, 1.8), 1.2),
                changing("keen-eyed", Rarity.COMMON, Map.of(Capacity.ACCURACY, 1.4, Capacity.VISION, 1.5), 1.5),
                changing("elusive", Rarity.COMMON, Map.of(Capacity.EVASION, 1.4), 1.3),
                changing("hardened", Rarity.COMMON, Map.of(Capacity.MITIGATION, 6.0), 1.3),
                new MobEnchantment("mending", Rarity.UNCOMMON,
                        Enchantment.mending("regeneration", 1, Amount.share(0.05)), 1.3),
                new MobEnchantment("stone-shelled", Rarity.UNCOMMON, Enchantment.charged("stone-shell", 1,
                        new Charges(Uses.Use.ABSORB, Amount.share(0.4), REFILL)), 1.55));
    }

    private static MobEnchantment changing(String word, Rarity rarity, Map<Capacity, Double> changes, double worth) {
        return new MobEnchantment(word, rarity, Enchantment.changing(word, 1, changes), worth);
    }
}
