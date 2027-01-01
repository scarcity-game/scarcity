package com.pessimisticit.scarcity.world.gen;

import com.pessimisticit.scarcity.world.model.Position;
import java.util.List;
import java.util.SplittableRandom;

/** A fortress in Penrose caves ({@link Fortress}, #1699), held to what every cave area is. */
class WorldGenFortressTest extends CaveAreaContract {

    private static final double BOX = 36.0;
    private static final double SIDE = Fortress.leastSide(MOVER);
    private static final Fortress FORTRESS = Fortress.fit(
            List.of(new Position(0.0, 0.0), new Position(BOX, 0.0), new Position(BOX, BOX), new Position(0.0, BOX)),
            SIDE, MOVER, new Chance(new SplittableRandom(1))).orElseThrow();
    private static final Tessellation TILING = FORTRESS.tessellation(Tessellation.Penrose.DEFAULT);

    @Override
    double width() {
        return BOX;
    }

    @Override
    double height() {
        return BOX;
    }

    @Override
    int maxWalls() {
        return 900;
    }

    @Override
    CellGraph graph(Chance chance) {
        return TILING.make(BOX, BOX, SIDE, chance);
    }

    @Override
    Generator generator() {
        return new CaveGenerator(CaveGenerator.Settings.DEFAULT, FORTRESS);
    }

    @Override
    Layout layout(long seed) {
        return new WorldGen(TILING, generator()).make(
                new WorldGen.Frame(BOX, BOX, SIDE, new Outline.Box()), MOVER, new SplittableRandom(seed));
    }
}
