package com.pessimisticit.scarcity.codex.wing;

import com.pessimisticit.scarcity.world.model.Floor;
import com.pessimisticit.scarcity.world.model.Scenery;
import com.pessimisticit.scarcity.world.model.rules.Rarity;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** A family laid to rest with all it owned, and those who came for that: jewellery, and gear of the old make. */
public final class Tomb extends Wing {

    public Tomb() {
        super("tomb", Set.of(4, 8, 12));
    }

    @Override
    Map<Rarity, List<String>> natives() {
        return Map.of(
                Rarity.COMMON, List.of(
                        "skeleton-knight", "wight", "grave-lord", "bone-tyrant", "death-knight"),
                Rarity.UNCOMMON, List.of(
                        "giant-scorpion", "bandit-captain", "ghoul", "wraith", "dread-wraith", "dire-centipede",
                        "soul-reaper", "stone-basilisk"),
                Rarity.RARE, List.of(
                        "cutthroat", "skeleton-warrior", "giant-centipede", "adder"));
    }

    @Override
    Map<Rarity, List<String>> loot() {
        return Map.of(
                Rarity.COMMON, List.of(
                        "short-sword", "cloak", "round-shield", "potion-of-healing"),
                Rarity.UNCOMMON, List.of(
                        "copper-ring", "copper-bracelet", "amulet", "broadsword", "mace", "spear", "scale-armour",
                        "greaves", "great-helm", "tower-shield"),
                Rarity.RARE, List.of(
                        "plate-armour", "potion-of-life", "potion-of-experience"));
    }

    @Override
    public Map<String, Double> ways() {
        return Map.of("squares", 2.0, "squares-maze", 2.0);
    }

    @Override
    public List<String> walls() {
        return List.of("sandstone", "limestone", "marble");
    }

    @Override
    public List<Floor> floors() {
        return List.of(Floor.SAND, Floor.FLAGSTONE);
    }

    @Override
    public Map<Rarity, List<String>> scenery() {
        return Map.of(
                Rarity.COMMON, List.of(Scenery.SARCOPHAGUS),
                Rarity.UNCOMMON, List.of(Scenery.STATUE, Scenery.BRAZIER),
                Rarity.RARE, List.of(Scenery.SKULL_CANDLE));
    }
}
