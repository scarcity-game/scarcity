package com.pessimisticit.scarcity.codex.wing;

import com.pessimisticit.scarcity.world.model.Floor;
import com.pessimisticit.scarcity.world.model.Scenery;
import com.pessimisticit.scarcity.world.model.rules.Rarity;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Whatever thrives in the heat: arms heavy enough to need forging twice. */
public final class MagmaChamber extends Wing {

    public MagmaChamber() {
        super("magma chamber", Set.of(8, 12));
    }

    @Override
    Map<Rarity, List<String>> natives() {
        return Map.of(
                Rarity.COMMON, List.of(
                        "magma-ooze", "fire-drake", "flame-spirit", "fire-giant", "hellhound"),
                Rarity.UNCOMMON, List.of(
                        "lesser-demon", "greater-demon", "stone-basilisk", "ancient-dragon", "pit-fiend",
                        "demon-lord"),
                Rarity.RARE, List.of(
                        "fire-ant", "imp", "storm-drake"));
    }

    @Override
    Map<Rarity, List<String>> loot() {
        return Map.of(
                Rarity.COMMON, List.of(
                        "mace", "warhammer", "potion-of-healing"),
                Rarity.UNCOMMON, List.of(
                        "battle-axe", "great-axe", "maul", "great-flail", "flail", "morning-star", "scale-armour",
                        "gauntlets", "iron-boots", "potion-of-berserk-rage", "potion-of-stone-shell"),
                Rarity.RARE, List.of(
                        "plate-armour", "potion-of-strength", "potion-of-life"));
    }

    @Override
    public Map<String, Double> ways() {
        return Map.of("voronoi", 2.0, "penrose", 1.0, "rhombille", 1.0);
    }

    @Override
    public List<String> walls() {
        return List.of("basalt", "obsidian");
    }

    @Override
    public List<Floor> floors() {
        return List.of(Floor.CLAY, Floor.SAND);
    }

    @Override
    public Map<Rarity, List<String>> marks() {
        return Map.of(
                Rarity.COMMON, List.of(Scenery.SCORCH, Scenery.FLOOR_CRACK, Scenery.WALL_CRACK),
                Rarity.UNCOMMON, List.of(Scenery.PEBBLES),
                Rarity.RARE, List.of(Scenery.FLOOR_STAIN, Scenery.GARGOYLE));
    }

    @Override
    public Map<Rarity, List<String>> scenery() {
        return Map.of(
                Rarity.COMMON, List.of(Scenery.LAVA),
                Rarity.UNCOMMON, List.of(Scenery.STALAGMITE, Scenery.BRAZIER));
    }
}
