package com.pessimisticit.scarcity.codex.wing;

import com.pessimisticit.scarcity.world.model.Floor;
import com.pessimisticit.scarcity.world.model.Scenery;
import com.pessimisticit.scarcity.world.model.rules.Rarity;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Scales and stings between the reeds: light arms and what helps to get away. */
public final class Swamp extends Wing {

    public Swamp() {
        super("swamp", Set.of(4, 8));
    }

    @Override
    Map<Rarity, List<String>> natives() {
        return Map.of(
                Rarity.COMMON, List.of(
                        "crocodile", "python", "basilisk", "giant-lizard", "giant-wasp", "stone-basilisk"),
                Rarity.UNCOMMON, List.of(
                        "adder", "giant-newt", "grey-ooze", "ochre-jelly", "black-pudding", "giant-centipede",
                        "fire-drake"),
                Rarity.RARE, List.of(
                        "green-slime", "toadstool", "giant-beetle", "ghoul", "brood-queen"));
    }

    @Override
    Map<Rarity, List<String>> loot() {
        return Map.of(
                Rarity.COMMON, List.of(
                        "javelin", "spear", "leather-boots", "potion-of-healing"),
                Rarity.UNCOMMON, List.of(
                        "sabre", "hatchet", "quarterstaff", "pike", "hide-barding", "studded-armour", "buckler",
                        "potion-of-dodging", "potion-of-stealth", "potion-of-regeneration", "potion-of-accuracy",
                        "potion-of-haste"),
                Rarity.RARE, List.of(
                        "potion-of-life", "potion-of-experience"));
    }

    @Override
    public Map<String, Double> ways() {
        return Map.of("voronoi-drunkards-walk", 3.0, "hexagons", 2.0, "voronoi", 1.0);
    }

    @Override
    public List<String> walls() {
        return List.of("oak", "pine", "slate");
    }

    @Override
    public List<Floor> floors() {
        return List.of(Floor.MOSS, Floor.CLAY);
    }

    @Override
    public Map<Rarity, List<String>> marks() {
        return Map.of(
                Rarity.COMMON, List.of(Scenery.PUDDLE, Scenery.WEEDS, Scenery.DAMP),
                Rarity.UNCOMMON, List.of(Scenery.FERN, Scenery.MOULD, Scenery.IVY),
                Rarity.RARE, List.of(Scenery.FLOOR_STAIN, Scenery.PEBBLES));
    }

    @Override
    public Map<Rarity, List<String>> scenery() {
        return Map.of(
                Rarity.COMMON, List.of(Scenery.REEDS),
                Rarity.UNCOMMON, List.of(Scenery.LICHEN),
                Rarity.RARE, List.of(Scenery.GLOWING_OOZE, Scenery.GLOW_WORMS));
    }
}
