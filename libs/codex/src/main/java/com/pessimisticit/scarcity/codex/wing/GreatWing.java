package com.pessimisticit.scarcity.codex.wing;

import java.util.List;

/**
 * A wing that every game has: twelve areas behind an entrance of its own on floor 12, for creatures of level 36 to 64
 * (docs/areas.md, "Wings"; #1642).
 */
abstract class GreatWing extends Wing {

    private static final int ENTRANCE = 12;
    private static final List<Double> MOB_LEVELS =
            List.of(36.0, 38.5, 41.0, 43.5, 46.0, 48.5, 51.0, 53.5, 56.0, 58.5, 61.0, 64.0);

    GreatWing(String name) {
        super(name, ENTRANCE, MOB_LEVELS);
    }

    @Override
    public final boolean inEveryGame() {
        return true;
    }

    @Override
    public final int hoard() {
        return 8;
    }
}
