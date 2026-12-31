package com.pessimisticit.scarcity.codex.wing;

import com.pessimisticit.scarcity.world.model.Floor;
import com.pessimisticit.scarcity.world.model.Scenery;
import com.pessimisticit.scarcity.world.model.rules.Rarity;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Whatever dens in the dark: potions, as nothing there wears anything. */
public final class BeastCave extends Wing {

    public BeastCave() {
        super("cave", Set.of(4, 8, 12));
    }

    @Override
    Map<Rarity, List<String>> natives() {
        return Map.of(
                Rarity.COMMON, List.of(
                        "cave-bear", "giant-bat", "giant-spider", "cave-drake", "black-pudding", "brood-queen",
                        "storm-drake", "brown-bear", "primal-bear", "dire-centipede"),
                Rarity.UNCOMMON, List.of(
                        "cave-spider", "giant-scorpion", "gazer", "ochre-jelly", "stone-basilisk", "night-panther",
                        "elder-gazer", "troll", "cave-bat", "abyssal-ooze", "great-serpent", "tyrant-gazer"),
                Rarity.RARE, List.of(
                        "toadstool", "razorcap", "grey-ooze", "python", "giant-centipede", "ancient-dragon",
                        "elder-wyrm", "frost-wyrm"));
    }

    @Override
    Map<Rarity, List<String>> loot() {
        return Map.of(
                Rarity.COMMON, List.of(
                        "pebble", "potion-of-healing", "leather-boots", "javelin"),
                Rarity.UNCOMMON, List.of(
                        "potion-of-regeneration", "potion-of-eagle-eyes", "potion-of-keen-ears", "potion-of-stealth",
                        "potion-of-haste", "potion-of-stone-shell", "potion-of-dodging", "hide-barding",
                        "studded-armour"),
                Rarity.RARE, List.of(
                        "potion-of-experience", "potion-of-life", "potion-of-strength"));
    }

    @Override
    public Map<String, Double> ways() {
        return Map.of("voronoi", 3.0, "voronoi-drunkards-walk", 2.0);
    }

    @Override
    public List<String> walls() {
        return List.of("limestone", "granite", "slate", "basalt");
    }

    @Override
    public List<Floor> floors() {
        return List.of(Floor.DIRT, Floor.SAND, Floor.CLAY);
    }

    @Override
    public Map<Rarity, List<String>> scenery() {
        return Map.of(
                Rarity.COMMON, List.of(Scenery.STALAGMITE, Scenery.LICHEN),
                Rarity.RARE, List.of(Scenery.GLOW_WORMS));
    }
}
