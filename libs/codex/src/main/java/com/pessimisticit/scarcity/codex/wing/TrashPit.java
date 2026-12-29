package com.pessimisticit.scarcity.codex.wing;

import com.pessimisticit.scarcity.world.model.Enchantment;
import com.pessimisticit.scarcity.world.model.Floor;
import com.pessimisticit.scarcity.world.model.Progression;
import com.pessimisticit.scarcity.world.model.Scenery;
import com.pessimisticit.scarcity.world.model.mob.MobEnchantment;
import com.pessimisticit.scarcity.world.model.rules.FloorPlan;
import com.pessimisticit.scarcity.world.model.rules.FloorPlan.Furniture;
import com.pessimisticit.scarcity.world.model.rules.FloorPlan.Lying;
import com.pessimisticit.scarcity.world.model.rules.FloorPlan.Mob;
import com.pessimisticit.scarcity.world.model.rules.Rarity;
import com.pessimisticit.scarcity.world.model.rules.Treasure;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The lair of a great bear that has slain many adventurers, and what is left of them: five enchanted pieces, each where
 * its owner fell. The bear lies in its den in the north-east, before one of them. Every way is wide enough for it, so
 * nowhere is safe from it, but the pillars hide one.
 */
public final class TrashPit extends CraftedFloor {

    private static final String MAP = """
            ##########################################
            ##########################################
            ###############################...########
            ############################.........#####
            #################....m..###...........####
            ##############..............i.......t.####
            #############.....t....#.........b.....###
            ############..###.....###.............####
            ###########...###......#..........m...####
            ##########....###....................#####
            ##########..i.....................########
            ##########.......m.......i.....###########
            ##########......................##########
            ########.....t......###............#######
            ######...m..........###...........g.######
            ####.................................#####
            ###........................m.........#####
            ##..<.......##.g..t.............t....#####
            ###.....#########.......###.........######
            ####...#####################.i.....#######
            ###############################.##########
            ##########################################
            ##########################################
            """;

    /** As much toughness as makes its max hp about three times what it was. */
    private static final double TOUGH = 57.5;

    private static final MobEnchantment MONSTROUS = new MobEnchantment("monstrous", Rarity.RARE,
            Enchantment.teaching("monstrous", 1, Progression.TOUGHNESS, TOUGH), 2.8);

    /** What an adventurer may have carried: a weapon as likely as a piece of armour. */
    private static final List<String> GEAR = List.of(
            "longsword", "battle-axe", "mace", "warhammer", "spear", "morning-star", "greatsword", "halberd",
            "chain-mail", "studded-armour", "open-helm", "kite-shield", "mail-chausses", "gauntlets", "iron-boots",
            "cloak");

    public TrashPit() {
        super("trash pit", new FloorPlan(MAP, "voronoi", 1.0, "limestone", Floor.DIRT, Map.of(
                'b', new Mob("brown-bear", 8.0, MONSTROUS),
                't', new Lying(Treasure.enchanted(GEAR, Set.of())),
                'i', new Furniture(Scenery.STALAGMITE),
                'm', new Furniture(Scenery.LICHEN),
                'g', new Furniture(Scenery.GRAVESTONE))));
    }
}
