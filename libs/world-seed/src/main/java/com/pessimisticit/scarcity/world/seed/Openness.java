package com.pessimisticit.scarcity.world.seed;

import com.pessimisticit.scarcity.world.gen.CaveGenerator;
import com.pessimisticit.scarcity.world.gen.Chance;
import com.pessimisticit.scarcity.world.gen.DrunkardsWalkGenerator;
import com.pessimisticit.scarcity.world.gen.Generator;
import com.pessimisticit.scarcity.world.gen.MazeGenerator;
import com.pessimisticit.scarcity.world.gen.Outline;
import com.pessimisticit.scarcity.world.gen.RoomsAndCorridors;

/**
 * How open an area is, drawn per area (#395) as a truncated gaussian centred on the old fixed value
 * (the constants are {@link AreaShape}'s), and what it makes of the generator.
 */
record Openness(double mean, double min, double max, GeneratorOf generator) {

    double draw(Chance chance) {
        return chance.truncatedGaussian(mean, AreaShape.OPENNESS_SD * mean, min, max);
    }

    /** The generator for a drawn openness value, an area's shape and the least share of its box the outline covers. */
    @FunctionalInterface
    interface GeneratorOf {
        Generator of(double openness, AreaShape shape, double share);
    }

    /**
     * Rooms and corridors: the room sides are today's times the drawn {@code factor}, but never under
     * {@link #ROOM_CELLS} cells across (a room a cell or two across cannot be made), the largest at least half as
     * big again as the smallest.
     */
    private static RoomsAndCorridors rooms(double factor, AreaShape shape) {
        RoomsAndCorridors.Settings base = RoomsAndCorridors.Settings.DEFAULT;
        double min = Math.max(base.minSide() * factor, ROOM_CELLS * shape.cellSide());
        double max = Math.max(base.maxSide() * factor, 1.5 * min);
        return new RoomsAndCorridors(new RoomsAndCorridors.Settings(base.minRooms(), base.maxRooms(), min, max,
                ROOM_ATTEMPTS));
    }

    /** The fewest cells across a room (today's smallest, 2.4 m of 0.8 m cells, is three). */
    private static final double ROOM_CELLS = 2.0;

    /** The caves an area of {@code shape} has, of the drawn {@code fill}. */
    private static CaveGenerator caves(double fill, AreaShape shape, double share) {
        return new CaveGenerator(caveSettings(fill, shape, share));
    }

    /**
     * Caves: the drawn {@code fill}, and {@code minRoomy}, the cells a disc must reach, kept to
     * {@link #ROOMY_SHARE} of the area's cells (at most today's 40), since a small area has few cells to ask for:
     * the cells of the least {@code share} of its box the outline may cover ({@link Outline#leastShare}).
     */
    static CaveGenerator.Settings caveSettings(double fill, AreaShape shape, double share) {
        CaveGenerator.Settings base = CaveGenerator.Settings.DEFAULT;
        double cells = share * shape.width() * shape.height() / (shape.cellSide() * shape.cellSide());
        int roomy = (int) Math.max(1, Math.min(base.minRoomy(), Math.floor(ROOMY_SHARE * cells)));
        return new CaveGenerator.Settings(fill, base.smoothing(), base.minRegion(), roomy, CAVE_ATTEMPTS);
    }

    /**
     * How often a room that touches another is drawn again: today's 20 times five, as rooms are big for a small area.
     */
    private static final int ROOM_ATTEMPTS = 100;

    /**
     * How often a cave is drawn again before giving up: today's 10 times four, as an area with few cells fails a draw
     * more often.
     */
    private static final int CAVE_ATTEMPTS = 40;

    /** The share of an area's cells a cave must have a disc-sized way through; today's 40 of 675 is 6%. */
    private static final double ROOMY_SHARE = 0.06;

    static final Openness ROOMS = new Openness(AreaShape.ROOMS_MEAN, AreaShape.ROOMS_MIN,
            AreaShape.ROOMS_MAX, (factor, shape, _) -> rooms(factor, shape));
    static final Openness CAVES = new Openness(AreaShape.FILL_MEAN,
            AreaShape.FILL_MIN, AreaShape.FILL_MAX, Openness::caves);
    static final Openness MAZE = new Openness(AreaShape.LOOPS_MEAN,
            AreaShape.LOOPS_MIN, AreaShape.LOOPS_MAX, (loops, _, _) -> maze(loops));

    static final Openness WALK = new Openness(AreaShape.WALK_MEAN,
            AreaShape.WALK_MIN, AreaShape.WALK_MAX, (open, _, _) -> walk(open));

    /** A drunkard's walk (#423) that opens {@code open} of the area it could. */
    private static DrunkardsWalkGenerator walk(double open) {
        DrunkardsWalkGenerator.Settings base = DrunkardsWalkGenerator.Settings.DEFAULT;
        return new DrunkardsWalkGenerator(
                new DrunkardsWalkGenerator.Settings(open, base.walkers(), base.straightness()));
    }

    /** A maze (#422) whose chambers the tree didn't join are joined with probability {@code loops}. */
    private static MazeGenerator maze(double loops) {
        return new MazeGenerator(new MazeGenerator.Settings(MazeGenerator.Settings.DEFAULT.chamber(), loops));
    }
}
