package com.pessimisticit.scarcity.world.gen;

/** The {@link WorldGen.Frame} of a level filling its box, as the tests mostly make them. */
final class Frames {

    private Frames() {
    }

    /** A {@code width} by {@code height} box of cells of the least side a passer of radius {@code passer} fits. */
    static WorldGen.Frame box(double width, double height, double passer) {
        return new WorldGen.Frame(width, height, WorldGen.cellSize(passer), new Outline.Box());
    }
}
