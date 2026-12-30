package com.pessimisticit.scarcity.world.seed;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.data.Offset.offset;

import com.pessimisticit.scarcity.world.gen.Chance;
import com.pessimisticit.scarcity.world.gen.WorldGen;
import com.pessimisticit.scarcity.world.model.Draws;
import com.pessimisticit.scarcity.world.model.rules.SpawnTable;
import java.util.ArrayList;
import java.util.DoubleSummaryStatistics;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;
import java.util.random.RandomGenerator;
import org.junit.jupiter.api.Test;

/**
 * The size, openness and cell side of each level (#395): drawn in order, over their ranges, and every corner makes
 * a level.
 */
class LevelShapeTest {

    private static final double LEAST = WorldGen.cellSize(Levels.PASSER_RADIUS);
    private static final int SWEEP = 300;
    /**
     * How many of the sweep's seeds make a full level (#441; all 300 before): every draw still
     * lands at full size, and the extremes are the corner sweep's.
     */
    private static final int LEVELS = 100;
    private static final double JUST_UNDER = 1.0 - 1e-9;

    @Test
    void theShapeIsDrawnAfterTheStrategyAndMaterialInOrderWithItsDistributions() {
        for (int seed = 0; seed < 30; seed++) {
            Levels.Level level = new Levels(LevelShape.Ranges.FULL, Mice.TABLE).make(0, new SplittableRandom(seed));
            SplittableRandom rng = afterStrategyAndMaterial(seed);
            double width = new Draws(rng).truncatedGaussian(LevelShape.WIDTH_MEAN, LevelShape.WIDTH_SD,
                    LevelShape.MIN_WIDTH, LevelShape.MAX_WIDTH).value();
            double height = new Draws(rng).truncatedGaussian(LevelShape.HEIGHT_MEAN, LevelShape.HEIGHT_SD,
                    LevelShape.MIN_HEIGHT, LevelShape.MAX_HEIGHT).value();
            LevelShape.Box box = new LevelShape.Box(width, height);
            Population.draw(Mice.TABLE, 0, box, Population.maxRadius(box, LevelShape.Ranges.FULL), rng);
            double side = new Draws(rng).truncatedGaussian(LevelShape.SIDE_MEAN * LEAST, LevelShape.SIDE_SD * LEAST,
                    LevelShape.SIDE_MIN * LEAST, LevelShape.SIDE_MAX * LEAST).value();
            assertThat(level.width()).isEqualTo(width);
            assertThat(level.height()).isEqualTo(height);
            assertThat(level.cellSide()).isEqualTo(side).isGreaterThanOrEqualTo(LEAST);
            rng.nextDouble(); // the outline
            assertOpenness(level, rng);
        }
    }

    /** The source of level {@code seed} with its strategy and wall material drawn. */
    private static SplittableRandom afterStrategyAndMaterial(long seed) {
        SplittableRandom rng = new SplittableRandom(seed);
        new Draws(rng).categorical(Levels.STRATEGY_WEIGHTS);
        new Chance(rng).wallMaterial(List.of());
        return rng;
    }

    /** The openness, drawn next from {@code rng} over its generator's range, is what the generator was given. */
    private static void assertOpenness(Levels.Level level, SplittableRandom rng) {
        String type = (String) level.generator().get("type");
        Map<?, ?> params = (Map<?, ?>) level.generator().get("params");
        Map<String, String> what = Map.of("cave", "fill", "maze", "loops", "rooms-and-corridors", "roomSides",
                "drunkards-walk", "share");
        Map<String, Range> ranges = Map.of(
                "cave", new Range(LevelShape.FILL_MEAN, LevelShape.FILL_MIN, LevelShape.FILL_MAX),
                "maze", new Range(LevelShape.LOOPS_MEAN, LevelShape.LOOPS_MIN, LevelShape.LOOPS_MAX),
                "rooms-and-corridors", new Range(LevelShape.ROOMS_MEAN, LevelShape.ROOMS_MIN, LevelShape.ROOMS_MAX),
                "drunkards-walk", new Range(LevelShape.WALK_MEAN, LevelShape.WALK_MIN, LevelShape.WALK_MAX));
        Range range = ranges.get(type);
        double openness = new Draws(rng).truncatedGaussian(range.mean(), LevelShape.OPENNESS_SD * range.mean(),
                range.min(), range.max()).value();
        if (type.equals("rooms-and-corridors")) {
            double min = Math.max(2.4 * openness, 2.0 * level.cellSide());
            assertThat((double) params.get("minSide")).isEqualTo(min);
            assertThat((double) params.get("maxSide")).isEqualTo(Math.max(5.6 * openness, 1.5 * min));
        } else {
            assertThat(params.get(what.get(type))).isEqualTo(openness);
        }
        Map<?, ?> tessellation = (Map<?, ?>) level.tessellation().get("params");
        if (tessellation.containsKey("size")) {
            assertThat(tessellation.get("size")).isEqualTo(level.cellSide());
        }
    }

    @Test
    void everySeedOfASweepMakesALevelAndTheSizesAndSidesCoverTheirRanges() {
        // The sizes and sides over SWEEP shapes, drawn as Levels.make draws them but without making
        // the level (#441); a full level is made for the first LEVELS of them.
        DoubleSummaryStatistics widths = new DoubleSummaryStatistics();
        DoubleSummaryStatistics heights = new DoubleSummaryStatistics();
        DoubleSummaryStatistics sides = new DoubleSummaryStatistics();
        for (int seed = 0; seed < SWEEP; seed++) {
            Chance chance = new Chance(new SplittableRandom(seed));
            LevelShape shape = LevelShape.Ranges.FULL.box(chance)
                    .shape(chance, Levels.PASSER_RADIUS, LevelShape.Ranges.FULL);
            widths.accept(shape.width());
            heights.accept(shape.height());
            sides.accept(shape.cellSide());
        }
        for (int seed = 0; seed < LEVELS; seed++) {
            Levels.Level level = Levels.mainDungeon().make(seed % 4, new SplittableRandom(seed));
            assertThat(level.up().x()).as("seed " + seed).isBetween(0.0, level.width());
            assertThat(level.up().y()).as("seed " + seed).isBetween(0.0, level.height());
            assertThat(level.stairsDown().getFirst().position().x()).isBetween(0.0, level.width());
            assertThat(level.stairsDown().getFirst().position().y()).isBetween(0.0, level.height());
            assertThat(level.walls()).as("seed " + seed).isNotEmpty();
            assertThat(level.cells()).as("seed " + seed).isNotEmpty();
        }
        assertThat(widths.getAverage()).isCloseTo(LevelShape.WIDTH_MEAN, offset(3.0));
        assertThat(widths.getMin()).isLessThan(LevelShape.WIDTH_MEAN - 2 * LevelShape.WIDTH_SD);
        assertThat(widths.getMax()).isGreaterThan(LevelShape.WIDTH_MEAN + LevelShape.WIDTH_SD);
        assertThat(heights.getAverage()).isCloseTo(LevelShape.HEIGHT_MEAN, offset(3.0));
        assertThat(heights.getMin()).isLessThan(LevelShape.HEIGHT_MEAN - 2 * LevelShape.HEIGHT_SD);
        assertThat(heights.getMax()).isGreaterThan(LevelShape.HEIGHT_MEAN + LevelShape.HEIGHT_SD);
        assertThat(sides.getMin()).isGreaterThanOrEqualTo(LEAST).isLessThan(1.05 * LEAST);
        assertThat(sides.getMax()).isGreaterThan(1.3 * LEAST).isLessThan(LevelShape.SIDE_MAX * LEAST);
    }

    @Test
    void aLevelOfAnyDepthIsMadeWithCellsItsBiggestMobFitsThrough() {
        LevelShape.Ranges small = new LevelShape.Ranges(20.0, 30.0, 15.0, 22.0, 1.0, 1.3);
        SpawnTable dungeon = SpawnTable.of(SpawnTable.DUNGEON);
        double widest = 0.0;
        for (int seed = 0; seed < LEVELS; seed++) {
            for (LevelShape.Ranges ranges : List.of(small, LevelShape.Ranges.FULL)) {
                Levels.Level level = new Levels(ranges, dungeon).make(seed % 17, new SplittableRandom(seed));
                assertThat(level.mobs()).as("seed " + seed).isNotEmpty();
                double biggest = level.mobs().stream().mapToDouble(mob -> mob.creature().radius()).max().orElseThrow();
                assertThat(level.cellSide()).as("seed " + seed)
                        .isGreaterThanOrEqualTo(WorldGen.cellSize(level.passage()));
                // One varied beyond what the ways are made for still has the room kept from the walls.
                assertThat(biggest).as("seed " + seed).isLessThan(level.passage() + WorldGen.MARGIN);
                widest = Math.max(widest, biggest);
            }
        }
        assertThat(widest).as("the giants come too").isGreaterThan(0.8);
    }

    @Test
    void narrowRangesGiveSmallLevelsDrawnAsGaussiansOverThem() {
        LevelShape.Ranges small = new LevelShape.Ranges(20.0, 21.0, 15.0, 16.0, 1.0, 1.1);
        for (int seed = 0; seed < 10; seed++) {
            Levels.Level level = new Levels(small, Mice.TABLE).make(0, new SplittableRandom(seed));
            assertThat(level.width()).isBetween(20.0, 21.0);
            assertThat(level.height()).isBetween(15.0, 16.0);
            assertThat(level.cellSide()).isBetween(LEAST, 1.1 * LEAST);
            double width = new Draws(afterStrategyAndMaterial(seed)).truncatedGaussian(21.0, LevelShape.WIDTH_SD,
                    20.0, 21.0).value();
            assertThat(level.width()).as("the mean held inside the range").isEqualTo(width);
        }
        assertThat(LevelShape.Ranges.FULL.maxWidth()).isEqualTo(LevelShape.MAX_WIDTH);
        assertThatThrownBy(() -> new LevelShape.Ranges(20.0, 20.0, 15.0, 16.0, 1.0, 1.1))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new LevelShape.Ranges(20.0, 21.0, 15.0, 16.0, 0.9, 1.1))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void theSameSeedMakesTheSameLevel() {
        Levels.Level levelA = Levels.mainDungeon().make(2, new SplittableRandom(11));
        Levels.Level levelB = Levels.mainDungeon().make(2, new SplittableRandom(11));

        assertThat(levelA).usingRecursiveComparison().isEqualTo(levelB);
        assertThat(levelA.width()).isEqualTo(levelB.width());
        assertThat(Levels.mainDungeon().make(2, new SplittableRandom(12)).width()).isNotEqualTo(levelA.width());
    }

    @Test
    void everyCornerOfTheRangesMakesALevel() {
        int made = 0;
        for (int way = 0; way < Levels.STRATEGIES.size(); way++) {
            for (double w : new double[] {0.0, JUST_UNDER}) {
                for (double h : new double[] {0.0, JUST_UNDER}) {
                    for (double side : new double[] {LevelShape.SIDE_MIN, LevelShape.SIDE_MAX}) {
                        for (boolean open : new boolean[] {false, true}) {
                            for (double[] outline : OUTLINE_CORNERS) {
                                for (int rounds : roundsOf(way)) {
                                    Levels.Level level = corner(way, w, h, side, open, outline, rounds);
                                    assertThat(level.walls()).isNotEmpty();
                                    assertThat(level.cells()).isNotEmpty();
                                    made++;
                                }
                            }
                        }
                    }
                }
            }
        }
        assertThat(made)
                .as("16 corners, each as a triangle, an octagon and a star, Voronoi at the fewest, middle and most "
                        + "rounds")
                .isEqualTo((Levels.STRATEGIES.size() + 2 * 2) * 48);
    }

    /** Whether strategy {@code way} is on a Voronoi tessellation, which draws its relaxation rounds. */
    private static boolean voronoi(int way) {
        return Levels.STRATEGIES.get(way).startsWith("voronoi");
    }

    /**
     * The relaxation rounds to try for strategy {@code way}: Voronoi's fewest, a middle and most, else none
     * ({@code -1}).
     */
    private static List<Integer> roundsOf(int way) {
        return voronoi(way) ? List.of(0, 2, Levels.RELAXATION_WEIGHTS.size() - 1) : List.of(-1);
    }

    /** An openness draw's centre and truncation. */
    private record Range(double mean, double min, double max) {
    }

    /**
     * Strategy {@code way}'s openness: room sides for squares, loops for a maze, a drunkard's walk's share, else the
     * caves' fill.
     */
    private static Range opennessOf(int way) {
        String name = Levels.STRATEGIES.get(way);
        if (name.equals("squares")) {
            return new Range(LevelShape.ROOMS_MEAN, LevelShape.ROOMS_MIN, LevelShape.ROOMS_MAX);
        }
        if (name.endsWith("-drunkards-walk")) {
            return new Range(LevelShape.WALK_MEAN, LevelShape.WALK_MIN, LevelShape.WALK_MAX);
        }
        return name.endsWith("-maze") ? new Range(LevelShape.LOOPS_MEAN, LevelShape.LOOPS_MIN, LevelShape.LOOPS_MAX)
                : new Range(LevelShape.FILL_MEAN, LevelShape.FILL_MIN, LevelShape.FILL_MAX);
    }

    /** The {@code level.outline} and {@code outline.sides} points of a triangle, an octagon and a star. */
    private static final double[][] OUTLINE_CORNERS = {{0.25, 0.0}, {0.25, JUST_UNDER}, {0.75, 0.0}};

    /**
     * The level whose draws are the given points: {@code u} of the way along each uniform, the side and openness
     * values.
     */
    private static Levels.Level corner(int way, double widthAt, double heightAt, double side, boolean open,
            double[] outlineAt, int rounds) {
        Range range = opennessOf(way);
        double target = open ? range.min() : range.max();
        double sideTimes = side == LevelShape.SIDE_MAX ? side - 1e-9 : side;
        return level(way, widthAt, heightAt, sideTimes, target, outlineAt, rounds, 1);
    }

    /**
     * The level of strategy {@code way} whose width and height are {@code widthAt} and {@code heightAt} of the
     * way across their ranges, with the side in times the least, the openness value, the outline and side
     * count points, a Voronoi level's relaxation {@code rounds} (ignored for the others) and later draws from
     * {@code seed}. The mouse's count and species are drawn between the height and the side, at 0.
     */
    private static Levels.Level level(int way, double widthAt, double heightAt, double sideTimes, double openness,
            double[] outlineAt, int rounds, long seed) {
        double mean = opennessOf(way).mean();
        List<Double> uniforms = voronoi(way)
                ? List.of(strategyPoint(way), 0.0, 0.0, outlineAt[0],
                        categoricalPoint(Levels.RELAXATION_WEIGHTS, rounds), outlineAt[1])
                : List.of(strategyPoint(way), 0.0, 0.0, outlineAt[0], outlineAt[1]);
        List<Double> gaussians = List.of(
                z(LevelShape.MIN_WIDTH, LevelShape.MAX_WIDTH, widthAt, LevelShape.WIDTH_MEAN, LevelShape.WIDTH_SD),
                z(LevelShape.MIN_HEIGHT, LevelShape.MAX_HEIGHT, heightAt, LevelShape.HEIGHT_MEAN,
                        LevelShape.HEIGHT_SD),
                0.0,
                (sideTimes - LevelShape.SIDE_MEAN) / LevelShape.SIDE_SD,
                (openness - mean) / (LevelShape.OPENNESS_SD * mean));
        return new Levels(LevelShape.Ranges.FULL, Mice.TABLE)
                .make(0, new Scripted(new SplittableRandom(seed), uniforms, gaussians));
    }

    /** A source that gives the first draws it is told to, then continues from {@code rest}. */
    /** The middle of strategy {@code way}'s share of the categorical's unit interval. */
    private static double strategyPoint(int way) {
        return categoricalPoint(Levels.STRATEGY_WEIGHTS, way);
    }

    /** The middle of option {@code i}'s share of a categorical's unit interval, by {@code weights}. */
    private static double categoricalPoint(List<Double> weights, int way) {
        double total = weights.stream().mapToDouble(Double::doubleValue).sum();
        double before = weights.subList(0, way).stream().mapToDouble(Double::doubleValue).sum();
        return (before + weights.get(way) / 2) / total;
    }

    /** The standard normal point giving the value {@code at} of the way across [min, max), kept just inside it. */
    private static double z(double min, double max, double at, double mean, double sd) {
        double value = Math.clamp(min + at * (max - min), min + 1e-6, max - 1e-6);
        return (value - mean) / sd;
    }

    private static final class Scripted implements RandomGenerator {
        private final RandomGenerator rest;
        private final List<Double> uniforms;
        private final List<Double> gaussians;
        private int u;
        private int g;

        Scripted(RandomGenerator rest, List<Double> uniforms, List<Double> gaussians) {
            this.rest = rest;
            this.uniforms = new ArrayList<>(uniforms);
            this.gaussians = new ArrayList<>(gaussians);
        }

        @Override
        public long nextLong() {
            return rest.nextLong();
        }

        @Override
        public double nextDouble() {
            return u < uniforms.size() ? uniforms.get(u++) : rest.nextDouble();
        }

        @Override
        public double nextGaussian() {
            return g < gaussians.size() ? gaussians.get(g++) : rest.nextGaussian();
        }
    }
}
