package com.pessimisticit.scarcity.world.seed;

import com.pessimisticit.scarcity.world.model.rules.SpawnTable;
import java.util.List;
import java.util.Map;

/** A spawn table of mice alone, one to a level whatever its size: for tests of a level rather than of what lives in it. */
final class Mice {

    static final SpawnTable TABLE = new SpawnTable(1e6, 1.0, 1.0, 1.0,
            List.of(new SpawnTable.Commonness("common", 1.0, List.of("mouse"))), Map.of(), 1.0, List.of());

    private Mice() {
    }
}
