package com.pessimisticit.scarcity.codex.wing;

import com.pessimisticit.scarcity.world.model.Floor;
import com.pessimisticit.scarcity.world.model.Scenery;
import com.pessimisticit.scarcity.world.model.rules.Rarity;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** An old wood without a sun, and its beasts: spears, light armour and what one can throw. */
public final class Forest extends Wing {

    public Forest() {
        super("forest", Set.of(4, 8, 12));
    }

    @Override
    Map<Rarity, List<String>> natives() {
        return Map.of(
                Rarity.COMMON, List.of(
                        "dire-wolf", "brown-bear", "great-stag", "cave-bear", "moon-wolf", "night-panther",
                        "primal-bear"),
                Rarity.UNCOMMON, List.of(
                        "warg", "wild-bull", "lion", "python", "troll", "storm-drake", "great-serpent",
                        "troll-king"),
                Rarity.RARE, List.of(
                        "wolf", "dire-boar", "lynx", "eagle", "panther"));
    }

    @Override
    Map<Rarity, List<String>> loot() {
        return Map.of(
                Rarity.COMMON, List.of(
                        "javelin", "spear", "leather-armour", "potion-of-healing"),
                Rarity.UNCOMMON, List.of(
                        "hatchet", "quarterstaff", "pike", "studded-armour", "hide-barding", "leather-boots",
                        "cloak", "dart", "potion-of-eagle-eyes", "potion-of-keen-ears", "potion-of-stealth"),
                Rarity.RARE, List.of(
                        "spiked-collar", "potion-of-life", "potion-of-strength"));
    }

    @Override
    public Map<String, Double> ways() {
        return Map.of("voronoi", 2.0, "voronoi-drunkards-walk", 1.0, "penrose", 1.0);
    }

    @Override
    public List<String> walls() {
        return List.of("oak", "pine");
    }

    @Override
    public List<Floor> floors() {
        return List.of(Floor.MOSS, Floor.DIRT);
    }

    @Override
    public Map<Rarity, List<String>> marks() {
        return Map.of(
                Rarity.COMMON, List.of(Scenery.WEEDS, Scenery.FERN, Scenery.IVY),
                Rarity.UNCOMMON, List.of(Scenery.PEBBLES, Scenery.MOULD, Scenery.PUDDLE),
                Rarity.RARE, List.of(Scenery.SCUFFS, Scenery.WALL_CRACK));
    }

    @Override
    public Map<Rarity, List<String>> scenery() {
        return Map.of(
                Rarity.COMMON, List.of(Scenery.TREE),
                Rarity.UNCOMMON, List.of(Scenery.LICHEN, Scenery.REEDS),
                Rarity.RARE, List.of(Scenery.GLOW_WORMS));
    }
}
