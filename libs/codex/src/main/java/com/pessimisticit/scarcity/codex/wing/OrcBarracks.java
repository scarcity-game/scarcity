package com.pessimisticit.scarcity.codex.wing;

import com.pessimisticit.scarcity.world.model.Floor;
import com.pessimisticit.scarcity.world.model.Scenery;
import com.pessimisticit.scarcity.world.model.rules.Rarity;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Orcs, goblins and the ogres they hire, in square rooms: arms and armour. */
public final class OrcBarracks extends Wing {

    public OrcBarracks() {
        super("orc barracks", Set.of(4, 8));
    }

    @Override
    Map<Rarity, List<String>> natives() {
        return Map.of(
                Rarity.COMMON, List.of(
                        "orc", "orc-warrior", "goblin-chief", "orc-chieftain", "ogre-warlord"),
                Rarity.UNCOMMON, List.of(
                        "goblin-warrior", "warg", "ogre", "troll", "goblin", "troll-king", "hill-giant"),
                Rarity.RARE, List.of(
                        "kobold-warrior", "young-ogre", "dire-wolf"));
    }

    @Override
    Map<Rarity, List<String>> loot() {
        return Map.of(
                Rarity.COMMON, List.of(
                        "mace", "spear", "round-shield", "open-helm", "ring-mail", "potion-of-healing"),
                Rarity.UNCOMMON, List.of(
                        "battle-axe", "great-axe", "sabre", "halberd", "glaive", "pike", "warhammer", "morning-star",
                        "kite-shield", "chain-mail", "brigandine", "scale-armour", "iron-boots", "gauntlets",
                        "greaves", "great-helm", "tower-shield", "potion-of-berserk-rage"),
                Rarity.RARE, List.of(
                        "great-flail", "maul", "plate-armour", "potion-of-strength"));
    }

    @Override
    public Map<String, Double> ways() {
        return Map.of("squares", 3.0, "squares-maze", 1.0);
    }

    @Override
    public List<String> walls() {
        return List.of("oak", "pine", "brick", "granite");
    }

    @Override
    public List<Floor> floors() {
        return List.of(Floor.DIRT, Floor.CLAY, Floor.FLAGSTONE);
    }

    @Override
    public Map<Rarity, List<String>> scenery() {
        return Map.of(
                Rarity.COMMON, List.of(Scenery.WALL_TORCH, Scenery.BANNER),
                Rarity.UNCOMMON, List.of(Scenery.BRAZIER));
    }
}
