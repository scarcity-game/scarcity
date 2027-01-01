package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.Scenery;
import com.pessimisticit.scarcity.world.model.rules.DungeonBranch;
import com.pessimisticit.scarcity.world.model.rules.Fitting;
import com.pessimisticit.scarcity.world.model.rules.Rarity;
import java.util.List;
import java.util.Map;

/** What the main dungeon's fortresses are furnished with. */
interface MainDungeonFittings extends DungeonBranch {

    @Override
    default Map<Fitting, Map<Rarity, List<String>>> fortressFittings() {
        return Map.of(
            Fitting.BARRACKS, Map.of(Rarity.COMMON, List.of(Scenery.BUNK),
                    Rarity.UNCOMMON, List.of(Scenery.WEAPON_RACK), Rarity.RARE, List.of(Scenery.BRAZIER)),
            Fitting.STORE, Map.of(Rarity.COMMON, List.of(Scenery.BARREL, Scenery.CRATE),
                    Rarity.RARE, List.of(Scenery.ORE_CART)),
            Fitting.MESS, Map.of(Rarity.COMMON, List.of(Scenery.TABLE),
                    Rarity.UNCOMMON, List.of(Scenery.BARREL, Scenery.BRAZIER)),
            Fitting.HANGING, Map.of(Rarity.COMMON, List.of(Scenery.WALL_TORCH),
                    Rarity.UNCOMMON, List.of(Scenery.BANNER, Scenery.TAPESTRY),
                    Rarity.RARE, List.of(Scenery.CANDLES)));
    }
}
