package com.pessimisticit.scarcity.codex.wing;

import com.pessimisticit.scarcity.world.model.Floor;
import com.pessimisticit.scarcity.world.model.Scenery;
import com.pessimisticit.scarcity.world.model.rules.Rarity;
import java.util.List;
import java.util.Map;

/**
 * Demons, twelve floors of them. What they hoard is worn and drunk more than wielded: jewellery, always enchanted, and
 * potions.
 */
public final class Torment extends GreatWing {

    public Torment() {
        super("place of torment");
    }

    @Override
    Map<Rarity, List<String>> natives() {
        return Map.of(
                Rarity.COMMON, List.of(
                        "pit-fiend", "hellhound", "demon-lord", "archdemon"),
                Rarity.UNCOMMON, List.of(
                        "greater-demon", "fire-giant", "tyrant-gazer"),
                Rarity.RARE, List.of(
                        "elder-gazer", "lesser-demon", "elder-wyrm"));
    }

    @Override
    Map<Rarity, List<String>> loot() {
        return Map.of(
                Rarity.COMMON, List.of(
                        "rapier", "cloak", "potion-of-healing"),
                Rarity.UNCOMMON, List.of(
                        "copper-ring", "copper-bracelet", "amulet", "dirk", "quarterstaff", "potion-of-haste",
                        "potion-of-berserk-rage", "potion-of-regeneration", "potion-of-stone-shell"),
                Rarity.RARE, List.of(
                        "potion-of-experience", "potion-of-life", "potion-of-strength", "spiked-collar"));
    }

    @Override
    public Map<String, Double> ways() {
        return Map.of("penrose", 2.0, "voronoi", 1.0, "rhombille-maze", 1.0);
    }

    @Override
    public List<String> walls() {
        return List.of("obsidian", "iron", "steel");
    }

    @Override
    public List<Floor> floors() {
        return List.of(Floor.CLAY, Floor.SAND);
    }

    @Override
    public Map<Rarity, List<String>> marks() {
        return Map.of(
                Rarity.COMMON, List.of(Scenery.SCORCH, Scenery.FLOOR_STAIN, Scenery.WALL_CRACK),
                Rarity.UNCOMMON, List.of(Scenery.FLOOR_CRACK, Scenery.GARGOYLE, Scenery.WALL_ALTAR),
                Rarity.RARE, List.of(Scenery.SCUFFS));
    }

    @Override
    public Map<Rarity, List<String>> scenery() {
        return Map.of(
                Rarity.COMMON, List.of(Scenery.BRAZIER),
                Rarity.UNCOMMON, List.of(Scenery.STALAGMITE, Scenery.STATUE),
                Rarity.RARE, List.of(Scenery.SKULL_CANDLE));
    }
}
