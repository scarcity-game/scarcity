package com.pessimisticit.scarcity.world.gen;

import com.pessimisticit.scarcity.world.model.Position;
import java.util.SplittableRandom;

/** Hexagons kept open inside Voronoi caves ({@link Tessellation.Inlaid}, #1699), held to what every cave area is. */
class WorldGenInlaidTest extends CaveAreaContract {

    private static final Patch PATCH = Patch.regular(new Position(W / 2, H / 2), 4.0, 8, 0.3);
    private static final Tessellation TILING =
            new Tessellation.Inlaid(Tessellation.Voronoi.DEFAULT, new Tessellation.Hexagons(), PATCH);

    @Override
    CellGraph graph(Chance chance) {
        return TILING.make(W, H, WorldGen.cellSize(MOVER), chance);
    }

    @Override
    Generator generator() {
        return new CaveGenerator(CaveGenerator.Settings.DEFAULT, PATCH);
    }

    /** A cell cut at the seam can leave a wall only millimetres thick. */
    @Override
    double pastAnEdge() {
        return 1e-6;
    }

    @Override
    Layout layout(long seed) {
        return new WorldGen(TILING, generator()).make(Frames.box(W, H, MOVER), MOVER, new SplittableRandom(seed));
    }
}
