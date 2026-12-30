package com.pessimisticit.scarcity.codex.wing;

import com.pessimisticit.scarcity.world.model.Floor;
import com.pessimisticit.scarcity.world.model.Scenery;
import com.pessimisticit.scarcity.world.model.rules.Rarity;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Orcs and kobolds dig here, and what they dug into lives beside them: hammers, axes and iron. */
public final class Mine extends Wing {

    public Mine() {
        super("mine", Set.of(4, 8));
    }

    @Override
    Map<Rarity, List<String>> natives() {
        return Map.of(
                Rarity.COMMON, List.of(
                        "orc", "orc-warrior", "orc-chieftain", "giant-scorpion", "ogre-warlord", "troll",
                        "hill-giant"),
                Rarity.UNCOMMON, List.of(
                        "goblin-chief", "ogre", "giant-spider", "ochre-jelly", "black-pudding", "stone-basilisk",
                        "giant-centipede"),
                Rarity.RARE, List.of(
                        "kobold-warrior", "cave-bat", "giant-bat", "brood-queen"));
    }

    @Override
    Map<Rarity, List<String>> loot() {
        return Map.of(
                Rarity.COMMON, List.of(
                        "rock", "hatchet", "mace", "potion-of-healing"),
                Rarity.UNCOMMON, List.of(
                        "battle-axe", "warhammer", "great-axe", "maul", "iron-boots", "gauntlets", "open-helm",
                        "ring-mail", "chain-mail", "potion-of-stone-shell"),
                Rarity.RARE, List.of(
                        "amulet", "copper-ring", "potion-of-strength", "plate-armour"));
    }

    @Override
    public Map<String, Double> ways() {
        return Map.of("voronoi-drunkards-walk", 2.0, "squares-maze", 2.0);
    }

    @Override
    public List<String> walls() {
        return List.of("granite", "sandstone", "iron");
    }

    @Override
    public List<Floor> floors() {
        return List.of(Floor.DIRT, Floor.SAND);
    }

    @Override
    public Map<Rarity, List<String>> scenery() {
        return Map.of(
                Rarity.COMMON, List.of(Scenery.WALL_LAMP),
                Rarity.UNCOMMON, List.of(Scenery.ORE_CART, Scenery.STALAGMITE));
    }
}
