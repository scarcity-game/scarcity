package com.pessimisticit.scarcity.codex.wing;

import com.pessimisticit.scarcity.world.model.Floor;
import com.pessimisticit.scarcity.world.model.Scenery;
import com.pessimisticit.scarcity.world.model.rules.Rarity;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Demons, and what burns with them: the heaviest arms there are. */
public final class FiendPit extends Wing {

    public FiendPit() {
        super("fiend pit", Set.of(8, 12));
    }

    @Override
    Map<Rarity, List<String>> natives() {
        return Map.of(
                Rarity.COMMON, List.of(
                        "lesser-demon", "greater-demon", "pit-fiend", "demon-lord", "hellhound"),
                Rarity.UNCOMMON, List.of(
                        "imp", "fire-drake", "fire-giant", "archdemon", "magma-ooze", "flame-spirit"),
                Rarity.RARE, List.of(
                        "elder-gazer", "fire-ant", "wraith", "dread-wraith"));
    }

    @Override
    Map<Rarity, List<String>> loot() {
        return Map.of(
                Rarity.COMMON, List.of(
                        "mace", "longsword", "potion-of-healing"),
                Rarity.UNCOMMON, List.of(
                        "great-axe", "greatsword", "glaive", "flail", "morning-star", "great-flail", "maul",
                        "spiked-collar", "scale-armour", "potion-of-berserk-rage", "potion-of-cleaving",
                        "potion-of-haste"),
                Rarity.RARE, List.of(
                        "plate-armour", "potion-of-strength", "potion-of-life"));
    }

    @Override
    public Map<String, Double> ways() {
        return Map.of("penrose", 2.0, "rhombille", 2.0, "rhombille-maze", 1.0);
    }

    @Override
    public List<String> walls() {
        return List.of("obsidian", "basalt", "iron");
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
                Rarity.RARE, List.of(Scenery.PEBBLES));
    }

    @Override
    public Map<Rarity, List<String>> scenery() {
        return Map.of(
                Rarity.COMMON, List.of(Scenery.BRAZIER),
                Rarity.UNCOMMON, List.of(Scenery.STATUE),
                Rarity.RARE, List.of(Scenery.BANNER, Scenery.SKULL_CANDLE));
    }
}
