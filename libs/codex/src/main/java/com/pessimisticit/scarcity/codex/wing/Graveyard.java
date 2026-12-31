package com.pessimisticit.scarcity.codex.wing;

import com.pessimisticit.scarcity.world.model.Floor;
import com.pessimisticit.scarcity.world.model.Scenery;
import com.pessimisticit.scarcity.world.model.rules.Rarity;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** The dead, among their graves: what they were buried with, blades and jewellery. */
public final class Graveyard extends Wing {

    public Graveyard() {
        super("graveyard", Set.of(4, 8, 12));
    }

    @Override
    Map<Rarity, List<String>> natives() {
        return Map.of(
                Rarity.COMMON, List.of(
                        "skeleton-knight", "ghoul", "wraith", "wight", "grave-lord", "dread-wraith", "bone-tyrant",
                        "soul-reaper", "death-knight"),
                Rarity.UNCOMMON, List.of(
                        "skeleton-warrior", "zombie", "skeleton", "ghost"),
                Rarity.RARE, List.of(
                        "giant-rat", "crow", "cave-bat", "giant-bat"));
    }

    @Override
    Map<Rarity, List<String>> loot() {
        return Map.of(
                Rarity.COMMON, List.of(
                        "cloak", "longsword", "round-shield", "potion-of-healing"),
                Rarity.UNCOMMON, List.of(
                        "dirk", "rapier", "broadsword", "greatsword", "coif", "chain-mail", "mail-chausses",
                        "great-helm", "tower-shield", "copper-ring", "copper-bracelet", "amulet",
                        "potion-of-stone-shell"),
                Rarity.RARE, List.of(
                        "plate-armour", "potion-of-experience", "potion-of-life"));
    }

    @Override
    public Map<String, Double> ways() {
        return Map.of("squares", 2.0, "squares-maze", 1.0, "rhombille-maze", 1.0, "hexagons", 1.0);
    }

    @Override
    public List<String> walls() {
        return List.of("marble", "limestone", "slate");
    }

    @Override
    public List<Floor> floors() {
        return List.of(Floor.DIRT, Floor.MOSS, Floor.FLAGSTONE);
    }

    @Override
    public Map<Rarity, List<String>> marks() {
        return Map.of(
                Rarity.COMMON, List.of(Scenery.WEEDS, Scenery.FLOOR_CRACK, Scenery.WALL_CRACK),
                Rarity.UNCOMMON, List.of(Scenery.IVY, Scenery.MOULD, Scenery.WALL_ALTAR, Scenery.GARGOYLE),
                Rarity.RARE, List.of(Scenery.FERN, Scenery.PUDDLE));
    }

    @Override
    public Map<Rarity, List<String>> scenery() {
        return Map.of(
                Rarity.COMMON, List.of(Scenery.GRAVESTONE),
                Rarity.UNCOMMON, List.of(Scenery.LICHEN, Scenery.STATUE),
                Rarity.RARE, List.of(Scenery.SKULL_CANDLE));
    }
}
