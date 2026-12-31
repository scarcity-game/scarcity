package com.pessimisticit.scarcity.codex.wing;

import com.pessimisticit.scarcity.world.model.Floor;
import com.pessimisticit.scarcity.world.model.Scenery;
import com.pessimisticit.scarcity.world.model.rules.FloorPlan;
import com.pessimisticit.scarcity.world.model.rules.FloorPlan.Furniture;
import com.pessimisticit.scarcity.world.model.rules.FloorPlan.Lying;
import com.pessimisticit.scarcity.world.model.rules.FloorPlan.Mob;
import com.pessimisticit.scarcity.world.model.rules.Treasure;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The crypt of a long dead warrior that orcs are digging in: what one needs to fight with one hand and a shield. Their
 * tunnel is one wide and turns often, so they come one at a time. It breaks into the gallery, a fine weapon of each
 * kind for one hand in its niches, and that leads to the grave, where the chieftain guards the shield and ring.
 */
public final class GladiatorsTomb extends CraftedFloor {

    private static final String MAP = """
            ######################################
            ######################################
            ###..l################################
            ##<....######...w.####################
            ##.....######.###.###########.b..b..##
            ###...#######.###.###########f....s.##
            ####.########..w#.##1#3#5#7##.......##
            ####......###.###.l....w....l...c..g##
            ######.##.###.######2#4#6#8##.......##
            ######o##.###.###############f....r.##
            #########..o..###############.b..b..##
            #########.############################
            #########..o##########################
            ######################################
            ######################################
            """;

    public GladiatorsTomb() {
        super("gladiator's tomb", new FloorPlan(MAP, "squares", 1.0, "sandstone", Floor.FLAGSTONE, Map.ofEntries(
                Map.entry('o', new Mob("orc", 6.0, null)),
                Map.entry('w', new Mob("orc-warrior", 8.5, null)),
                Map.entry('c', new Mob("orc-chieftain", 11.0, null)),
                Map.entry('1', fine("dirk")),
                Map.entry('2', fine("longsword")),
                Map.entry('3', fine("battle-axe")),
                Map.entry('4', fine("mace")),
                Map.entry('5', fine("warhammer")),
                Map.entry('6', fine("flail")),
                Map.entry('7', fine("club")),
                Map.entry('8', fine("spear")),
                Map.entry('s', fine("tower-shield")),
                Map.entry('r', new Lying(Treasure.enchanted(List.of("copper-ring"), Set.of("intelligence")))),
                Map.entry('g', new Furniture(Scenery.GRAVESTONE)),
                Map.entry('f', new Furniture(Scenery.BRAZIER)),
                Map.entry('b', new Furniture(Scenery.BANNER)),
                Map.entry('l', new Furniture(Scenery.WALL_TORCH)))));
    }

    private static Lying fine(String prototype) {
        return new Lying(Treasure.fine(prototype));
    }
}
