package com.pessimisticit.scarcity.world.seed;

import com.pessimisticit.scarcity.world.gen.Chance;
import com.pessimisticit.scarcity.world.gen.WorldGen;

/**
 * How big a dive level is, drawn per level (#395): the box's width and height and the cell side, each a
 * truncated gaussian centred on a level that played well (area a1d23b9b: 52.3 x 44.4 m, 1.0 m cells, fill
 * 0.53, Voronoi caves), spread over the range from very small to quite large. The
 * distributions are the named constants here; the openness ones sit with their strategy in
 * {@link Levels}. Each bound is where generation still succeeds for every seed of {@code LevelsTest}'s sweep.
 */
public record LevelShape(double width, double height, double cellSide) {

    /** Width's floor, in metres: a few rooms. */
    public static final double MIN_WIDTH = 20.0;

    /** The width's ceiling (exclusive), in metres: three times today's. */
    public static final double MAX_WIDTH = 72.0;

    /** Width's mean, in metres: the liked level's 52.3 m. */
    public static final double WIDTH_MEAN = 52.0;

    /** Width's sd, in metres: most levels 42 to 62 m, the whole range still reachable. */
    public static final double WIDTH_SD = 10.0;

    /** Height's floor, in metres, drawn separately from the width. */
    public static final double MIN_HEIGHT = 15.0;

    /** The height's ceiling (exclusive), in metres: three times today's. */
    public static final double MAX_HEIGHT = 54.0;

    /** Height's mean, in metres: the liked level's 44.4 m. */
    public static final double HEIGHT_MEAN = 44.0;

    /** Height's sd, in metres: most levels 36 to 52 m. */
    public static final double HEIGHT_SD = 8.0;

    /** The cell side's mean, in times the least side {@code cellSize(passer)}: the liked level's 1.0 m of 0.8 m. */
    public static final double SIDE_MEAN = 1.25;

    /** Its sd, in the same unit: moderate, so most levels stay under 1.5 and some reach 2. */
    public static final double SIDE_SD = 0.3;

    /** The floor, in the same unit: the diver must fit a one-cell passage, so never below {@code cellSize(passer)}. */
    public static final double SIDE_MIN = 1.0;

    /** The ceiling (exclusive), in the same unit: three times today's side, 1.4 m cells. */
    public static final double SIDE_MAX = 1.7;

    /** Openness's sd, as a share of the distribution's centre: wide, 20%. */
    public static final double OPENNESS_SD = 0.2;

    /**
     * Caves: the share of cells that start as rock ({@code fill}), centred on the liked level's 0.53, truncated
     * to [{@value #FILL_MIN}, {@value #FILL_MAX}): below that the rock is too sparse to make walls worth the name,
     * above it too few regions stay big enough to join.
     */
    public static final double FILL_MEAN = 0.53;
    public static final double FILL_MIN = 0.4;
    public static final double FILL_MAX = 0.6;

    /**
     * Rooms and corridors: a factor on the room sides (today's 2.4 to 5.6 m), centred on 1 (sd 0.2),
     * truncated to [{@value #ROOMS_MIN}, {@value #ROOMS_MAX}): 0.6 makes rooms of 1.4 to 3.4 m, hardly wider
     * than corridors; 1.3 makes 3.1 to 7.3 m.
     */
    public static final double ROOMS_MEAN = 1.0;
    public static final double ROOMS_MIN = 0.6;
    public static final double ROOMS_MAX = 1.3;

    /**
     * Mazes (#422): the chance each pair of neighbouring chambers the maze's tree didn't join is joined too
     * ({@code loops}), centred on 0.15 (sd 0.03), truncated to [{@value #LOOPS_MIN}, {@value #LOOPS_MAX}): few
     * enough that it reads as a maze, enough that not every way is a dead end.
     */
    public static final double LOOPS_MEAN = 0.15;
    public static final double LOOPS_MIN = 0.05;
    public static final double LOOPS_MAX = 0.3;

    /**
     * Drunkard's walks (#423): the share of the area the walkers could open that they do ({@code share}), centred on
     * 0.25 (sd 0.05), truncated to [{@value #WALK_MIN}, {@value #WALK_MAX}): below that a small level is a tunnel or
     * two, above it the tunnels run together.
     */
    public static final double WALK_MEAN = 0.25;
    public static final double WALK_MIN = 0.18;
    public static final double WALK_MAX = 0.35;

    /** How far up the ranges of width and height an extra large level's begin. */
    private static final double LARGE = 0.8;

    /**
     * The ranges the size and cell side are drawn from: {@link #FULL} in production, a narrow one where a test
     * wants small quick levels (services/world's {@code world.levels}). The widths and heights are the
     * gaussians of {@link #WIDTH_MEAN} and {@link #HEIGHT_MEAN}, each mean held inside the range, truncated
     * to [min, max); the side is the gaussian of {@link #SIDE_MEAN} and {@link #SIDE_SD} truncated to
     * [{@code sideMin}, {@code sideMax}) times the least side.
     */
    public record Ranges(double minWidth, double maxWidth, double minHeight, double maxHeight, double sideMin,
            double sideMax) {

        public static final Ranges FULL = new Ranges(MIN_WIDTH, MAX_WIDTH, MIN_HEIGHT, MAX_HEIGHT, SIDE_MIN, SIDE_MAX);

        public Ranges {
            if (!(minWidth > 0.0 && maxWidth > minWidth && minHeight > 0.0 && maxHeight > minHeight)) {
                throw new IllegalArgumentException("level ranges: need 0 < min < max for the width and the height");
            }
            if (!(sideMin >= SIDE_MIN && sideMax > sideMin)) {
                throw new IllegalArgumentException("level ranges: need " + SIDE_MIN + " <= sideMin < sideMax");
            }
        }

        /** The top fifth of these widths and heights, for an extra large level. */
        Ranges extraLarge() {
            return new Ranges(minWidth + LARGE * (maxWidth - minWidth), maxWidth,
                    minHeight + LARGE * (maxHeight - minHeight), maxHeight, sideMin, sideMax);
        }

        /** A level's width and height, each drawn. */
        Box box(Chance chance) {
            double width = centred(chance, WIDTH_MEAN, WIDTH_SD, minWidth, maxWidth);
            double height = centred(chance, HEIGHT_MEAN, HEIGHT_SD, minHeight, maxHeight);
            return new Box(width, height);
        }
    }

    /**
     * A level's box, drawn before its cell side: what lives in it, and so how wide its cells must be, depends on its
     * size.
     */
    record Box(double width, double height) {

        /**
         * The box with its cell side, drawn for a passer of {@code passerRadius}: for one bigger than the diver, never
         * so wide that the box is fewer than {@link Population#CELLS_ACROSS} cells across, unless the diver's could be.
         */
        LevelShape shape(Chance chance, double passerRadius, Ranges ranges) {
            double least = WorldGen.cellSize(passerRadius);
            double across = Math.min(width, height) / Population.CELLS_ACROSS;
            double max = Math.min(ranges.sideMax() * least,
                    Math.max(across, ranges.sideMax() * WorldGen.cellSize(Levels.PASSER_RADIUS)));
            double side = chance.truncatedGaussian(SIDE_MEAN * least, SIDE_SD * least, ranges.sideMin() * least, max);
            return new LevelShape(width, height, side);
        }
    }

    /** A gaussian of {@code mean}, held inside [min, max] so a narrow range is still quick to draw, truncated to it. */
    private static double centred(Chance chance, double mean, double sd, double min, double max) {
        return chance.truncatedGaussian(Math.clamp(mean, min, max), sd, min, max);
    }
}
