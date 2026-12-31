package com.pessimisticit.scarcity.codex.wing;

import com.pessimisticit.scarcity.world.model.Floor;
import com.pessimisticit.scarcity.world.model.Scenery;
import com.pessimisticit.scarcity.world.model.rules.Rarity;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Mushrooms, and all that feeds on rot: hardly a weapon, but many potions. */
public final class MushroomStash extends Wing {

    public MushroomStash() {
        super("mushroom stash", Set.of(4, 8));
    }

    @Override
    Map<Rarity, List<String>> natives() {
        return Map.of(
                Rarity.COMMON, List.of(
                        "death-cap", "spore-mother", "black-pudding", "ochre-jelly"),
                Rarity.UNCOMMON, List.of(
                        "giant-scorpion", "basilisk", "giant-spider", "troll", "brood-queen"),
                Rarity.RARE, List.of(
                        "toadstool", "razorcap", "green-slime", "grey-ooze", "giant-beetle", "giant-centipede"));
    }

    @Override
    Map<Rarity, List<String>> loot() {
        return Map.of(
                Rarity.COMMON, List.of(
                        "potion-of-healing", "club"),
                Rarity.UNCOMMON, List.of(
                        "potion-of-dodging", "potion-of-stealth", "potion-of-regeneration", "potion-of-haste",
                        "potion-of-stone-shell", "potion-of-berserk-rage", "potion-of-cleaving",
                        "potion-of-accuracy"),
                Rarity.RARE, List.of(
                        "potion-of-experience", "potion-of-life", "potion-of-strength"));
    }

    @Override
    public Map<String, Double> ways() {
        return Map.of("voronoi", 3.0, "voronoi-drunkards-walk", 1.0);
    }

    @Override
    public List<String> walls() {
        return List.of("slate", "limestone", "pine");
    }

    @Override
    public List<Floor> floors() {
        return List.of(Floor.MOSS, Floor.DIRT);
    }

    @Override
    public Map<Rarity, List<String>> marks() {
        return Map.of(
                Rarity.COMMON, List.of(Scenery.MOULD, Scenery.DAMP),
                Rarity.UNCOMMON, List.of(Scenery.FERN, Scenery.PUDDLE, Scenery.WEEDS, Scenery.WALL_CRACK),
                Rarity.RARE, List.of(Scenery.FLOOR_STAIN, Scenery.PEBBLES));
    }

    @Override
    public Map<Rarity, List<String>> scenery() {
        return Map.of(
                Rarity.COMMON, List.of(Scenery.GIANT_MUSHROOM),
                Rarity.UNCOMMON, List.of(Scenery.LICHEN),
                Rarity.RARE, List.of(Scenery.GLOWING_OOZE, Scenery.GLOW_WORMS));
    }
}
