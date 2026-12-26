package com.pessimisticit.scarcity.world.gen;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.BitSet;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;
import java.util.stream.LongStream;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * The drunkard's walk (#423): how much it opens, where a passer can go in it, and that it ends, on every tessellation.
 */
class DrunkardsWalkGeneratorTest {

    private static final double W = 24.0;
    private static final double H = 18.0;
    private static final DrunkardsWalkGenerator WALK = new DrunkardsWalkGenerator(
            DrunkardsWalkGenerator.Settings.DEFAULT);

    /** The generator takes this off a passer's need, against rounding. */
    private static final double ROUNDING = 1e-9;

    private static final List<Tessellation> TESSELLATIONS = List.of(new Tessellation.Squares(),
            Tessellation.Voronoi.DEFAULT, new Tessellation.Voronoi(0), Tessellation.Penrose.DEFAULT,
            new Tessellation.Hexagons(), new Tessellation.Rhombille(), new Tessellation.Fractalizing());

    /** Every tessellation for the diver and for a creature twice as big, whose cells are twice as wide. */
    static Stream<Arguments> tessellationsPassersAndSeeds() {
        return TESSELLATIONS.stream().flatMap(tessellation -> Stream.of(0.3, 0.6).flatMap(passer ->
                LongStream.range(0, 10).mapToObj(seed -> Arguments.of(tessellation, passer, seed))));
    }

    private static CellGraph graph(Tessellation tessellation, double passer, Chance chance) {
        return tessellation.make(W, H, WorldGen.cellSize(passer), chance);
    }

    private static double area(CellGraph graph, BitSet cells) {
        return cells.stream().mapToDouble(cell -> Geometry.area(graph.polygon(cell))).sum();
    }

    private static double area(CellGraph graph, List<Integer> cells) {
        return cells.stream().mapToDouble(cell -> Geometry.area(graph.polygon(cell))).sum();
    }

    @ParameterizedTest(name = "{0}, passer {1}, seed {2}")
    @MethodSource("tessellationsPassersAndSeeds")
    void theStairsAndEverySpawnAreInOneRegionOfThePassers(Tessellation tessellation, double passer, long seed) {
        Chance chance = new Chance(new SplittableRandom(seed));
        CellGraph graph = graph(tessellation, passer, chance);
        double need = passer + WorldGen.MARGIN;
        Plan plan = WALK.generate(graph, chance, need);

        BitSet used = new BitSet();
        plan.spawns().forEach(used::set);
        used.set(plan.up());
        used.set(plan.down());
        assertThat(used.cardinality()).as("spawns besides the stairs").isGreaterThan(2);
        assertThat(new Navigation(graph, plan.open(), need - 2 * ROUNDING).regions()).anyMatch(region -> {
            BitSet outside = (BitSet) used.clone();
            outside.andNot(region);
            return outside.isEmpty();
        });
    }

    @ParameterizedTest(name = "{0}, passer {1}, seed {2}")
    @MethodSource("tessellationsPassersAndSeeds")
    void theShareAskedForIsOpenAndLittleMore(Tessellation tessellation, double passer, long seed) {
        Chance chance = new Chance(new SplittableRandom(seed));
        CellGraph graph = graph(tessellation, passer, chance);
        double need = passer + WorldGen.MARGIN;
        Footing footing = new Footing(graph, need - ROUNDING, CaveGenerator.STAIRS_CLEAR);
        double openable = footing.area();
        BitSet inner = new BitSet();
        for (int cell = 0; cell < graph.size(); cell++) {
            inner.set(cell, !graph.onBorder(cell));
        }
        assertThat(openable).as("nearly all that isn't border")
                .isBetween(0.75 * area(graph, inner), area(graph, inner) + 1e-6);

        // Past the share by the last step and the stairs down's landing at most.
        double landing = footing.stairs().stream()
                .mapToDouble(cell -> area(graph, footing.landing(cell)))
                .max()
                .orElseThrow();
        double step = footing.stairs().stream()
                .flatMap(cell -> footing.steps(cell).stream())
                .mapToDouble(taken -> area(graph, taken.opens()))
                .max()
                .orElseThrow();
        for (double share : new double[] {0.18, 0.35, 0.6}) {
            Plan plan = new DrunkardsWalkGenerator(new DrunkardsWalkGenerator.Settings(share, 4, 3.0))
                    .generate(graph, new Chance(new SplittableRandom(seed)), need);
            assertThat(area(graph, plan.open())).isBetween(share * openable - 1e-6,
                    share * openable + landing + step + 1e-6);
        }
    }

    @Test
    void itsPlacesAreNarrowerThanCaves() {
        CaveGenerator caves = new CaveGenerator(CaveGenerator.Settings.DEFAULT);
        double walked = 0.0;
        double caved = 0.0;
        for (long seed = 0; seed < 10; seed++) {
            walked += meanClearance(WALK, seed);
            caved += meanClearance(caves, seed);
        }
        assertThat(walked).isLessThan(0.85 * caved);
    }

    /** The mean distance from an open cell's centroid to the nearest wall in a level of ordinary size. */
    private static double meanClearance(Generator generator, long seed) {
        Chance chance = new Chance(new SplittableRandom(seed));
        CellGraph graph = Tessellation.Voronoi.DEFAULT.make(52.0, 44.0, 1.0, chance);
        BitSet open = generator.generate(graph, chance, 0.4).open();
        double[] clearance = new OpenCells(graph, open).clearance();
        return open.stream().mapToDouble(cell -> clearance[cell]).average().orElseThrow();
    }

    @Test
    void aWalkIsDrawnFromItsSeedAndGivesItsSettings() {
        CellGraph graph = graph(new Tessellation.Hexagons(), 0.3, new Chance(new SplittableRandom(5)));
        Plan plan = WALK.generate(graph, new Chance(new SplittableRandom(5)), 0.4);

        assertThat(WALK.generate(graph, new Chance(new SplittableRandom(5)), 0.4)).isEqualTo(plan);
        assertThat(WALK.generate(graph, new Chance(new SplittableRandom(6)), 0.4).open()).isNotEqualTo(plan.open());
        assertThat(WALK.type()).isEqualTo("drunkards-walk");
        assertThat(WALK.params(0.4)).isEqualTo(Map.of("share", 0.25, "walkers", 4, "straightness", 3.0,
                "clearance", 0.4));
    }

    @Test
    void aTinyAreaStillGetsBothStairsWhateverTheShare() {
        // 7 x 7 squares, nine of which have room for stairs. The landing of the stairs up is past a small share by
        // itself.
        CellGraph graph = new Tessellation.Squares().make(5.7, 5.7, 0.8, new Chance(new SplittableRandom(1)));
        for (double share : new double[] {0.01, 0.25, 0.99}) {
            for (long seed = 0; seed < 50; seed++) {
                Plan plan = new DrunkardsWalkGenerator(new DrunkardsWalkGenerator.Settings(share, 3, 3.0))
                        .generate(graph, new Chance(new SplittableRandom(seed)), 0.3);
                assertThat(plan.up()).isNotEqualTo(plan.down());
                assertThat(plan.open().get(plan.up()) && plan.open().get(plan.down())).isTrue();
                assertThat(plan.open().stream()).noneMatch(graph::onBorder);
            }
        }
    }

    @Test
    void anAreaWithNoRoomForTwoStairsIsRefused() {
        CellGraph graph = new Tessellation.Squares().make(3.3, 3.3, 0.8, new Chance(new SplittableRandom(1)));
        assertThatThrownBy(() -> WALK.generate(graph, new Chance(new SplittableRandom(1)), 0.4))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("too small");
    }

    @Test
    void settingsAreChecked() {
        for (double share : new double[] {0.0, 1.0, Double.NaN}) {
            assertThatThrownBy(() -> new DrunkardsWalkGenerator.Settings(share, 4, 3.0))
                    .isInstanceOf(IllegalArgumentException.class);
        }
        assertThatThrownBy(() -> new DrunkardsWalkGenerator.Settings(0.25, 0, 3.0))
                .isInstanceOf(IllegalArgumentException.class);
        for (double straightness : new double[] {-0.1, 5.1, Double.NaN}) {
            assertThatThrownBy(() -> new DrunkardsWalkGenerator.Settings(0.25, 4, straightness))
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }
}
