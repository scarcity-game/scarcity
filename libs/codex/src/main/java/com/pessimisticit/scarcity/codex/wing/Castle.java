package com.pessimisticit.scarcity.codex.wing;

import com.pessimisticit.scarcity.world.model.Floor;
import com.pessimisticit.scarcity.world.model.Scenery;
import com.pessimisticit.scarcity.world.model.rules.Rarity;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** A lord's household that never left its posts: swords, shields and mail. */
public final class Castle extends Wing {

    public Castle() {
        super("castle", Set.of(8, 12));
    }

    @Override
    Map<Rarity, List<String>> natives() {
        return Map.of(
                Rarity.COMMON, List.of(
                        "man-at-arms", "knight", "castellan", "warlord"),
                Rarity.UNCOMMON, List.of(
                        "bandit-captain", "wight", "grave-lord", "death-knight", "lion", "hill-giant",
                        "frost-giant", "storm-giant"),
                Rarity.RARE, List.of(
                        "bandit", "cutthroat", "wild-dog", "dire-wolf"));
    }

    @Override
    Map<Rarity, List<String>> loot() {
        return Map.of(
                Rarity.COMMON, List.of(
                        "longsword", "kite-shield", "open-helm", "potion-of-healing"),
                Rarity.UNCOMMON, List.of(
                        "broadsword", "greatsword", "halberd", "glaive", "scale-armour", "brigandine",
                        "great-helm", "greaves", "gauntlets", "iron-boots", "tower-shield"),
                Rarity.RARE, List.of(
                        "plate-armour", "amulet", "potion-of-strength"));
    }

    @Override
    public Map<String, Double> ways() {
        return Map.of("squares", 3.0, "hexagons", 1.0);
    }

    @Override
    public List<String> walls() {
        return List.of("limestone", "granite", "brick");
    }

    @Override
    public List<Floor> floors() {
        return List.of(Floor.FLAGSTONE);
    }

    @Override
    public Map<Rarity, List<String>> scenery() {
        return Map.of(
                Rarity.COMMON, List.of(Scenery.BANNER, Scenery.WALL_TORCH),
                Rarity.UNCOMMON, List.of(Scenery.STATUE, Scenery.BRAZIER));
    }
}
