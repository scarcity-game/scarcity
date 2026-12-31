package com.pessimisticit.scarcity.codex.wing;

import com.pessimisticit.scarcity.world.model.Floor;
import com.pessimisticit.scarcity.world.model.Scenery;
import com.pessimisticit.scarcity.world.model.rules.Rarity;
import java.util.List;
import java.util.Map;

/** The dead that were strong when they lived, twelve floors of them: the best arms and armour there are. */
public final class Restlessness extends GreatWing {

    public Restlessness() {
        super("place of restlessness");
    }

    @Override
    Map<Rarity, List<String>> natives() {
        return Map.of(
                Rarity.COMMON, List.of(
                        "bone-tyrant", "soul-reaper", "death-knight", "barrow-king", "bone-dragon"),
                Rarity.UNCOMMON, List.of(
                        "dread-wraith", "grave-lord"),
                Rarity.RARE, List.of(
                        "wight", "skeleton-knight", "wraith"));
    }

    @Override
    Map<Rarity, List<String>> loot() {
        return Map.of(
                Rarity.COMMON, List.of(
                        "longsword", "kite-shield", "chain-mail", "potion-of-healing"),
                Rarity.UNCOMMON, List.of(
                        "battle-axe", "greatsword", "great-axe", "halberd", "warhammer", "great-flail", "maul",
                        "scale-armour", "great-helm", "greaves", "gauntlets", "iron-boots", "tower-shield",
                        "plate-armour"),
                Rarity.RARE, List.of(
                        "potion-of-strength", "potion-of-life", "potion-of-experience"));
    }

    @Override
    public Map<String, Double> ways() {
        return Map.of("squares", 2.0, "hexagons", 1.0, "squares-maze", 1.0, "rhombille", 1.0);
    }

    @Override
    public List<String> walls() {
        return List.of("marble", "basalt", "slate");
    }

    @Override
    public List<Floor> floors() {
        return List.of(Floor.FLAGSTONE, Floor.DIRT);
    }

    @Override
    public Map<Rarity, List<String>> scenery() {
        return Map.of(
                Rarity.COMMON, List.of(Scenery.GRAVESTONE, Scenery.STATUE),
                Rarity.UNCOMMON, List.of(Scenery.BANNER),
                Rarity.RARE, List.of(Scenery.CANDLES, Scenery.SKULL_CANDLE));
    }
}
