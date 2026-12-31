package com.pessimisticit.scarcity.codex.wing;

import com.pessimisticit.scarcity.world.model.Floor;
import com.pessimisticit.scarcity.world.model.Scenery;
import com.pessimisticit.scarcity.world.model.rules.Rarity;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** A giants' hold of square halls: heavy armour and shields. */
public final class Fortress extends Wing {

    public Fortress() {
        super("fortress", Set.of(8, 12));
    }

    @Override
    Map<Rarity, List<String>> natives() {
        return Map.of(
                Rarity.COMMON, List.of(
                        "hill-giant", "frost-giant", "fire-giant", "troll-king", "ogre-warlord",
                        "storm-giant", "mountain-giant"),
                Rarity.UNCOMMON, List.of(
                        "troll", "ogre", "bandit-captain", "orc-chieftain", "grave-lord", "warlord"),
                Rarity.RARE, List.of(
                        "lion", "dire-wolf", "bandit", "cutthroat", "storm-drake"));
    }

    @Override
    Map<Rarity, List<String>> loot() {
        return Map.of(
                Rarity.COMMON, List.of(
                        "open-helm", "kite-shield", "chain-mail", "potion-of-healing"),
                Rarity.UNCOMMON, List.of(
                        "great-club", "broadsword", "halberd", "warhammer", "brigandine", "scale-armour",
                        "great-helm", "greaves", "gauntlets", "iron-boots", "tower-shield", "potion-of-stone-shell"),
                Rarity.RARE, List.of(
                        "maul", "plate-armour", "amulet", "potion-of-strength"));
    }

    @Override
    public Map<String, Double> ways() {
        return Map.of("squares", 3.0, "hexagons", 1.0);
    }

    @Override
    public List<String> walls() {
        return List.of("granite", "sandstone", "steel", "iron");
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
