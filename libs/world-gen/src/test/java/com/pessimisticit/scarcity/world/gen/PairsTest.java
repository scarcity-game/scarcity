package com.pessimisticit.scarcity.world.gen;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.BitSet;
import java.util.List;
import java.util.SplittableRandom;
import java.util.stream.Stream;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

/** Every {@link Tessellation} with every {@link Generator} (#386): each pair makes levels a passer can cross. */
class PairsTest {

    private static final double DIVER = 0.3;
    private static final double W = 24.0;
    private static final double H = 18.0;
    private static final double NEED = DIVER + WorldGen.MARGIN;

    /**
     * A one-cell square corridor is {@code 2 NEED} wide, so its centroids are {@code NEED} from the walls to rounding.
     */
    private static final double ROUNDING = 1e-6;

    private static final List<Tessellation> TESSELLATIONS = List.of(new Tessellation.Squares(),
            Tessellation.Voronoi.DEFAULT, Tessellation.Penrose.DEFAULT,
            new Tessellation.Hexagons(), new Tessellation.Rhombille(), new Tessellation.Fractalizing());

    private static final List<Generator> GENERATORS = List.of(
            new RoomsAndCorridors(RoomsAndCorridors.Settings.DEFAULT),
            new CaveGenerator(CaveGenerator.Settings.DEFAULT),
            new MazeGenerator(MazeGenerator.Settings.DEFAULT),
            new DrunkardsWalkGenerator(DrunkardsWalkGenerator.Settings.DEFAULT), new OpenGenerator());

    static Stream<Arguments> pairs() {
        return TESSELLATIONS.stream().flatMap(tessellation -> GENERATORS.stream()
                .flatMap(generator -> Stream.iterate(0L, seed -> seed + 1)
                        .limit(20)
                        .map(seed -> Arguments.of(Named.of(tessellation.type(), tessellation),
                                Named.of(generator.type(), generator), seed))));
    }

    @ParameterizedTest(name = "{0} with {1}, seed {2}")
    @MethodSource("pairs")
    void theStairsAreJoinedForThePasser(Tessellation tessellation, Generator generator, long seed) {
        Chance chance = new Chance(new SplittableRandom(seed));
        CellGraph graph = tessellation.make(W, H, WorldGen.cellSize(DIVER), chance);
        Plan plan = generator.generate(graph, chance, NEED);
        BitSet open = plan.open();

        assertThat(plan.up()).isNotEqualTo(plan.down());
        assertThat(open.get(plan.up()) && open.get(plan.down())).isTrue();
        assertThat(new Navigation(graph, open, NEED - ROUNDING).regions()).as("the disc's regions")
                .anyMatch(region -> region.get(plan.up()) && region.get(plan.down()));
        assertThat(plan.spawns()).isNotEmpty()
                .allMatch(open::get)
                .noneMatch(cell -> cell == plan.up() || cell == plan.down());
        assertThat(open.stream()).noneMatch(graph::onBorder);
    }

    @ParameterizedTest(name = "{0} with {1}, seed {2}")
    @MethodSource("pairs")
    void makeIsTheTessellationThenTheGenerator(Tessellation tessellation, Generator generator, long seed) {
        Layout layout = new WorldGen(tessellation, generator).make(Frames.box(W, H, DIVER), DIVER,
                new SplittableRandom(seed));
        Chance chance = new Chance(new SplittableRandom(seed));
        CellGraph graph = tessellation.make(W, H, WorldGen.cellSize(DIVER), chance);
        Plan plan = generator.generate(graph, chance, NEED);

        assertThat(layout.up()).isEqualTo(graph.centroid(plan.up()));
        assertThat(layout.down()).isEqualTo(graph.centroid(plan.down()));
        assertThat(layout.cells()).hasSize(graph.size());
    }
}
