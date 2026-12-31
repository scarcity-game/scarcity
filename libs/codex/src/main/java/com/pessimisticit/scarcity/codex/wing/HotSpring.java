package com.pessimisticit.scarcity.codex.wing;

import com.pessimisticit.scarcity.world.model.Floor;
import com.pessimisticit.scarcity.world.model.Scenery;
import com.pessimisticit.scarcity.world.model.rules.Rarity;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Warm water under the rock, and the scales that bask in it: potions, and little else. */
public final class HotSpring extends Wing {

    public HotSpring() {
        super("hot spring", Set.of(4, 8));
    }

    @Override
    Map<Rarity, List<String>> natives() {
        return Map.of(
                Rarity.COMMON, List.of(
                        "crocodile", "basilisk", "cave-drake", "fire-drake", "stone-basilisk"),
                Rarity.UNCOMMON, List.of(
                        "python", "giant-lizard", "ochre-jelly", "troll", "wild-bull", "magma-ooze"),
                Rarity.RARE, List.of(
                        "giant-newt", "adder", "giant-wasp", "ancient-dragon"));
    }

    @Override
    Map<Rarity, List<String>> loot() {
        return Map.of(
                Rarity.COMMON, List.of(
                        "leather-boots", "potion-of-healing", "potion-of-regeneration"),
                Rarity.UNCOMMON, List.of(
                        "javelin", "spear", "sabre", "hide-barding", "buckler", "potion-of-dodging",
                        "potion-of-haste", "potion-of-stealth", "potion-of-eagle-eyes"),
                Rarity.RARE, List.of(
                        "potion-of-life", "potion-of-strength", "potion-of-experience"));
    }

    @Override
    public Map<String, Double> ways() {
        return Map.of("voronoi", 2.0, "hexagons", 2.0);
    }

    @Override
    public List<String> walls() {
        return List.of("limestone", "sandstone", "marble");
    }

    @Override
    public List<Floor> floors() {
        return List.of(Floor.SAND, Floor.CLAY);
    }

    @Override
    public Map<Rarity, List<String>> marks() {
        return Map.of(
                Rarity.COMMON, List.of(Scenery.PUDDLE, Scenery.DAMP, Scenery.PEBBLES),
                Rarity.UNCOMMON, List.of(Scenery.FLOOR_CRACK, Scenery.WALL_CRACK, Scenery.FERN),
                Rarity.RARE, List.of(Scenery.MOULD, Scenery.WEEDS));
    }

    @Override
    public Map<Rarity, List<String>> scenery() {
        return Map.of(
                Rarity.COMMON, List.of(Scenery.HOT_POOL),
                Rarity.UNCOMMON, List.of(Scenery.STALAGMITE, Scenery.REEDS),
                Rarity.RARE, List.of(Scenery.GLOW_WORMS));
    }
}
