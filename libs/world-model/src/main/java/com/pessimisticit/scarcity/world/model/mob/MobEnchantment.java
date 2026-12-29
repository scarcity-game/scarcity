package com.pessimisticit.scarcity.world.model.mob;

import com.pessimisticit.scarcity.world.model.Check;
import com.pessimisticit.scarcity.world.model.Enchantment;
import com.pessimisticit.scarcity.world.model.rules.Rarity;

/**
 * A kind of enchantment that a mob may have of its own (docs/creatures.md, "Variants"): content, one for each kind.
 *
 * @param word what its name says of it, in brackets: {@code goblin (quick)}
 * @param rarity how rare it is among them
 * @param enchantment what it does
 * @param worth what it multiplies the experience of killing the mob by: how much harder it makes it, as {@code
 * libs/combat-sim} measures ({@code floors.md})
 */
public record MobEnchantment(String word, Rarity rarity, Enchantment enchantment, double worth) {

    public MobEnchantment {
        Check.of("word").text(word);
        Check.of("rarity").required(rarity);
        Check.of("enchantment").required(enchantment);
        Check.of("worth").positive(worth);
    }
}
