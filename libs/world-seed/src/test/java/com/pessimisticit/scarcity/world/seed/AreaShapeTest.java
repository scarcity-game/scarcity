package com.pessimisticit.scarcity.world.seed;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.data.Offset.offset;

import com.pessimisticit.scarcity.world.gen.Chance;
import com.pessimisticit.scarcity.world.gen.WorldGen;
import com.pessimisticit.scarcity.world.model.Draws;
import com.pessimisticit.scarcity.world.model.rules.SpawnTable;
import com.pessimisticit.scarcity.world.seed.GeneratedAreas.GeneratedArea;
import java.util.ArrayList;
import java.util.DoubleSummaryStatistics;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;
import java.util.random.RandomGenerator;
import org.junit.jupiter.api.Test;

/**
 * The size, openness and cell side of each area (#395): drawn in order, over their ranges, and every corner makes
 * an area.
 */
class AreaShapeTest {

    private static final double LEAST = WorldGen.cellSize(GeneratedAreas.PASSER_RADIUS);
    private static final int SWEEP = 300;
    /**
     * How many of the sweep's seeds make a full area (#441; all 300 before): every draw still
     * lands at full size, and the extremes are the corner sweep's.
     */
    private static final int AREAS = 100;
    private static final double JUST_UNDER = 1.0 - 1e-9;

    @Test
    void theShapeIsDrawnAfterTheStrategyAndMaterialInOrderWithItsDistributions() {
        for (int seed = 0; seed < 30; seed++) {
            GeneratedArea generated = new GeneratedAreas(AreaShape.Ranges.FULL, Mice.TABLE)
                    .make(0, new SplittableRandom(seed));
            SplittableRandom rng = afterStrategyAndMaterial(seed);
            double width = new Draws(rng).truncatedGaussian(AreaShape.WIDTH_MEAN, AreaShape.WIDTH_SD,
                    AreaShape.MIN_WIDTH, AreaShape.MAX_WIDTH).value();
            double height = new Draws(rng).truncatedGaussian(AreaShape.HEIGHT_MEAN, AreaShape.HEIGHT_SD,
                    AreaShape.MIN_HEIGHT, AreaShape.MAX_HEIGHT).value();
            AreaShape.Box box = new AreaShape.Box(width, height);
            Population.draw(Mice.TABLE, 0, box, Population.maxRadius(box, AreaShape.Ranges.FULL), rng);
            double side = new Draws(rng).truncatedGaussian(AreaShape.SIDE_MEAN * LEAST, AreaShape.SIDE_SD * LEAST,
                    AreaShape.SIDE_MIN * LEAST, AreaShape.SIDE_MAX * LEAST).value();
            assertThat(generated.width()).isEqualTo(width);
            assertThat(generated.height()).isEqualTo(height);
            assertThat(generated.cellSide()).isEqualTo(side).isGreaterThanOrEqualTo(LEAST);
            rng.nextDouble(); // the outline
            assertOpenness(generated, rng);
        }
    }

    /** The source of area {@code seed} with its strategy and wall material drawn. */
    private static SplittableRandom afterStrategyAndMaterial(long seed) {
        SplittableRandom rng = new SplittableRandom(seed);
        new Draws(rng).categorical(GeneratedAreas.STRATEGY_WEIGHTS);
        new Chance(rng).wallMaterial(List.of());
        return rng;
    }

    /** The openness, drawn next from {@code rng} over its generator's range, is what the generator was given. */
    private static void assertOpenness(GeneratedArea generated, SplittableRandom rng) {
        String type = (String) generated.generator().get("type");
        Map<?, ?> params = (Map<?, ?>) generated.generator().get("params");
        Map<String, String> what = Map.of("cave", "fill", "maze", "loops", "rooms-and-corridors", "roomSides",
                "drunkards-walk", "share");
        Map<String, Range> ranges = Map.of(
                "cave", new Range(AreaShape.FILL_MEAN, AreaShape.FILL_MIN, AreaShape.FILL_MAX),
                "maze", new Range(AreaShape.LOOPS_MEAN, AreaShape.LOOPS_MIN, AreaShape.LOOPS_MAX),
                "rooms-and-corridors", new Range(AreaShape.ROOMS_MEAN, AreaShape.ROOMS_MIN, AreaShape.ROOMS_MAX),
                "drunkards-walk", new Range(AreaShape.WALK_MEAN, AreaShape.WALK_MIN, AreaShape.WALK_MAX));
        Range range = ranges.get(type);
        double openness = new Draws(rng).truncatedGaussian(range.mean(), AreaShape.OPENNESS_SD * range.mean(),
                range.min(), range.max()).value();
        if (type.equals("rooms-and-corridors")) {
            double min = Math.max(2.4 * openness, 2.0 * generated.cellSide());
            assertThat((double) params.get("minSide")).isEqualTo(min);
            assertThat((double) params.get("maxSide")).isEqualTo(Math.max(5.6 * openness, 1.5 * min));
        } else {
            assertThat(params.get(what.get(type))).isEqualTo(openness);
        }
        Map<?, ?> tessellation = (Map<?, ?>) generated.tessellation().get("params");
        if (tessellation.containsKey("size")) {
            assertThat(tessellation.get("size")).isEqualTo(generated.cellSide());
        }
    }

    @Test
    void everySeedOfASweepMakesAnAreaAndTheSizesAndSidesCoverTheirRanges() {
        // The sizes and sides over SWEEP shapes, drawn as GeneratedAreas.make draws them but without making
        // the area (#441); a full area is made for the first AREAS of them.
        DoubleSummaryStatistics widths = new DoubleSummaryStatistics();
        DoubleSummaryStatistics heights = new DoubleSummaryStatistics();
        DoubleSummaryStatistics sides = new DoubleSummaryStatistics();
        for (int seed = 0; seed < SWEEP; seed++) {
            Chance chance = new Chance(new SplittableRandom(seed));
            AreaShape shape = AreaShape.Ranges.FULL.box(chance)
                    .shape(chance, GeneratedAreas.PASSER_RADIUS, AreaShape.Ranges.FULL);
            widths.accept(shape.width());
            heights.accept(shape.height());
            sides.accept(shape.cellSide());
        }
        for (int seed = 0; seed < AREAS; seed++) {
            GeneratedArea generated = GeneratedAreas.mainDungeon().make(seed % 4, new SplittableRandom(seed));
            assertThat(generated.up().x()).as("seed " + seed).isBetween(0.0, generated.width());
            assertThat(generated.up().y()).as("seed " + seed).isBetween(0.0, generated.height());
            assertThat(generated.stairsDown().getFirst().position().x()).isBetween(0.0, generated.width());
            assertThat(generated.stairsDown().getFirst().position().y()).isBetween(0.0, generated.height());
            assertThat(generated.walls()).as("seed " + seed).isNotEmpty();
            assertThat(generated.cells()).as("seed " + seed).isNotEmpty();
        }
        assertThat(widths.getAverage()).isCloseTo(AreaShape.WIDTH_MEAN, offset(3.0));
        assertThat(widths.getMin()).isLessThan(AreaShape.WIDTH_MEAN - 2 * AreaShape.WIDTH_SD);
        assertThat(widths.getMax()).isGreaterThan(AreaShape.WIDTH_MEAN + AreaShape.WIDTH_SD);
        assertThat(heights.getAverage()).isCloseTo(AreaShape.HEIGHT_MEAN, offset(3.0));
        assertThat(heights.getMin()).isLessThan(AreaShape.HEIGHT_MEAN - 2 * AreaShape.HEIGHT_SD);
        assertThat(heights.getMax()).isGreaterThan(AreaShape.HEIGHT_MEAN + AreaShape.HEIGHT_SD);
        assertThat(sides.getMin()).isGreaterThanOrEqualTo(LEAST).isLessThan(1.05 * LEAST);
        assertThat(sides.getMax()).isGreaterThan(1.3 * LEAST).isLessThan(AreaShape.SIDE_MAX * LEAST);
    }

    @Test
    void anAreaOfAnyDepthIsMadeWithCellsItsBiggestMobFitsThrough() {
        AreaShape.Ranges small = new AreaShape.Ranges(20.0, 30.0, 15.0, 22.0, 1.0, 1.3);
        SpawnTable dungeon = SpawnTable.of(SpawnTable.DUNGEON);
        double widest = 0.0;
        for (int seed = 0; seed < AREAS; seed++) {
            for (AreaShape.Ranges ranges : List.of(small, AreaShape.Ranges.FULL)) {
                GeneratedArea generated = new GeneratedAreas(ranges, dungeon)
                        .make(seed % 17, new SplittableRandom(seed));
                assertThat(generated.mobs()).as("seed " + seed).isNotEmpty();
                double biggest = generated.mobs().stream().mapToDouble(mob -> mob.creature().radius()).max()
                        .orElseThrow();
                assertThat(generated.cellSide()).as("seed " + seed)
                        .isGreaterThanOrEqualTo(WorldGen.cellSize(generated.passage()));
                // One varied beyond what the ways are made for still has the room kept from the walls.
                assertThat(biggest).as("seed " + seed).isLessThan(generated.passage() + WorldGen.MARGIN);
                widest = Math.max(widest, biggest);
            }
        }
        assertThat(widest).as("the giants come too").isGreaterThan(0.8);
    }

    @Test
    void narrowRangesGiveSmallAreasDrawnAsGaussiansOverThem() {
        AreaShape.Ranges small = new AreaShape.Ranges(20.0, 21.0, 15.0, 16.0, 1.0, 1.1);
        for (int seed = 0; seed < 10; seed++) {
            GeneratedArea generated = new GeneratedAreas(small, Mice.TABLE).make(0, new SplittableRandom(seed));
            assertThat(generated.width()).isBetween(20.0, 21.0);
            assertThat(generated.height()).isBetween(15.0, 16.0);
            assertThat(generated.cellSide()).isBetween(LEAST, 1.1 * LEAST);
            double width = new Draws(afterStrategyAndMaterial(seed)).truncatedGaussian(21.0, AreaShape.WIDTH_SD,
                    20.0, 21.0).value();
            assertThat(generated.width()).as("the mean held inside the range").isEqualTo(width);
        }
        assertThat(AreaShape.Ranges.FULL.maxWidth()).isEqualTo(AreaShape.MAX_WIDTH);
        assertThatThrownBy(() -> new AreaShape.Ranges(20.0, 20.0, 15.0, 16.0, 1.0, 1.1))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new AreaShape.Ranges(20.0, 21.0, 15.0, 16.0, 0.9, 1.1))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void theSameSeedMakesTheSameArea() {
        GeneratedArea first = GeneratedAreas.mainDungeon().make(2, new SplittableRandom(11));
        GeneratedArea second = GeneratedAreas.mainDungeon().make(2, new SplittableRandom(11));

        assertThat(first).usingRecursiveComparison().isEqualTo(second);
        assertThat(first.width()).isEqualTo(second.width());
        assertThat(GeneratedAreas.mainDungeon().make(2, new SplittableRandom(12)).width()).isNotEqualTo(first.width());
    }

    @Test
    void everyCornerOfTheRangesMakesAnArea() {
        int made = 0;
        for (int way = 0; way < GeneratedAreas.STRATEGIES.size(); way++) {
            for (double w : new double[] {0.0, JUST_UNDER}) {
                for (double h : new double[] {0.0, JUST_UNDER}) {
                    for (double side : new double[] {AreaShape.SIDE_MIN, AreaShape.SIDE_MAX}) {
                        for (boolean open : new boolean[] {false, true}) {
                            for (double[] outline : OUTLINE_CORNERS) {
                                for (int rounds : roundsOf(way)) {
                                    GeneratedArea generated = corner(way, w, h, side, open, outline, rounds);
                                    assertThat(generated.walls()).isNotEmpty();
                                    assertThat(generated.cells()).isNotEmpty();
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
                .isEqualTo((GeneratedAreas.STRATEGIES.size() + 2 * 2) * 48);
    }

    /** Whether strategy {@code way} is on a Voronoi tessellation, which draws its relaxation rounds. */
    private static boolean voronoi(int way) {
        return GeneratedAreas.STRATEGIES.get(way).startsWith("voronoi");
    }

    /**
     * The relaxation rounds to try for strategy {@code way}: Voronoi's fewest, a middle and most, else none
     * ({@code -1}).
     */
    private static List<Integer> roundsOf(int way) {
        return voronoi(way) ? List.of(0, 2, GeneratedAreas.RELAXATION_WEIGHTS.size() - 1) : List.of(-1);
    }

    /** An openness draw's centre and truncation. */
    private record Range(double mean, double min, double max) {
    }

    /**
     * Strategy {@code way}'s openness: room sides for squares, loops for a maze, a drunkard's walk's share, else the
     * caves' fill.
     */
    private static Range opennessOf(int way) {
        String name = GeneratedAreas.STRATEGIES.get(way);
        if (name.equals("squares")) {
            return new Range(AreaShape.ROOMS_MEAN, AreaShape.ROOMS_MIN, AreaShape.ROOMS_MAX);
        }
        if (name.endsWith("-drunkards-walk")) {
            return new Range(AreaShape.WALK_MEAN, AreaShape.WALK_MIN, AreaShape.WALK_MAX);
        }
        return name.endsWith("-maze") ? new Range(AreaShape.LOOPS_MEAN, AreaShape.LOOPS_MIN, AreaShape.LOOPS_MAX)
                : new Range(AreaShape.FILL_MEAN, AreaShape.FILL_MIN, AreaShape.FILL_MAX);
    }

    /** The points of the draws of the outline and its sides for a triangle, an octagon and a star. */
    private static final double[][] OUTLINE_CORNERS = {{0.25, 0.0}, {0.25, JUST_UNDER}, {0.75, 0.0}};

    /**
     * The area whose draws are the given points: {@code u} of the way along each uniform, the side and openness
     * values.
     */
    private static GeneratedArea corner(int way, double widthAt, double heightAt, double side, boolean open,
            double[] outlineAt, int rounds) {
        Range range = opennessOf(way);
        double target = open ? range.min() : range.max();
        double sideTimes = side == AreaShape.SIDE_MAX ? side - 1e-9 : side;
        return generated(way, widthAt, heightAt, sideTimes, target, outlineAt, rounds, 1);
    }

    /**
     * The area of strategy {@code way} whose width and height are {@code widthAt} and {@code heightAt} of the
     * way across their ranges, with the side in times the least, the openness value, the outline and side
     * count points, a Voronoi area's relaxation {@code rounds} (ignored for the others) and later draws from
     * {@code seed}. The mouse's count and species are drawn between the height and the side, at 0.
     */
    private static GeneratedArea generated(int way, double widthAt, double heightAt, double sideTimes, double openness,
            double[] outlineAt, int rounds, long seed) {
        double mean = opennessOf(way).mean();
        List<Double> uniforms = voronoi(way)
                ? List.of(strategyPoint(way), 0.0, 0.0, outlineAt[0],
                        categoricalPoint(GeneratedAreas.RELAXATION_WEIGHTS, rounds), outlineAt[1])
                : List.of(strategyPoint(way), 0.0, 0.0, outlineAt[0], outlineAt[1]);
        List<Double> gaussians = List.of(
                z(AreaShape.MIN_WIDTH, AreaShape.MAX_WIDTH, widthAt, AreaShape.WIDTH_MEAN, AreaShape.WIDTH_SD),
                z(AreaShape.MIN_HEIGHT, AreaShape.MAX_HEIGHT, heightAt, AreaShape.HEIGHT_MEAN,
                        AreaShape.HEIGHT_SD),
                0.0,
                (sideTimes - AreaShape.SIDE_MEAN) / AreaShape.SIDE_SD,
                (openness - mean) / (AreaShape.OPENNESS_SD * mean));
        return new GeneratedAreas(AreaShape.Ranges.FULL, Mice.TABLE)
                .make(0, new Scripted(new SplittableRandom(seed), uniforms, gaussians));
    }

    /** A source that gives the first draws it is told to, then continues from {@code rest}. */
    /** The middle of strategy {@code way}'s share of the categorical's unit interval. */
    private static double strategyPoint(int way) {
        return categoricalPoint(GeneratedAreas.STRATEGY_WEIGHTS, way);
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
