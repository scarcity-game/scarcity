package com.pessimisticit.scarcity.world.gen;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.pessimisticit.scarcity.world.model.Position;
import java.util.Arrays;
import java.util.BitSet;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.SplittableRandom;
import java.util.stream.Stream;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

/** The maze's chambers, its tree and its loops (#422), on every tessellation. */
class MazeGeneratorTest {

    private static final double W = 24.0;
    private static final double H = 18.0;
    private static final double SIDE = WorldGen.cellSize(0.3);

    private static final List<Tessellation> TESSELLATIONS = List.of(new Tessellation.Squares(),
            Tessellation.Voronoi.DEFAULT, Tessellation.Penrose.DEFAULT, new Tessellation.Hexagons(),
            new Tessellation.Rhombille());

    static Stream<Arguments> tessellationsAndSeeds() {
        return TESSELLATIONS.stream().flatMap(tessellation -> Stream.of(1L, 2L, 3L)
                .map(seed -> Arguments.of(Named.of(tessellation.type(), tessellation), seed)));
    }

    private static CellGraph graph(Tessellation tessellation, long seed) {
        return tessellation.make(W, H, SIDE, new Chance(new SplittableRandom(seed)));
    }

    private static Chambers chambers(CellGraph graph) {
        return new Chambers(graph, MazeGenerator.Settings.DEFAULT.chamber() * graph.meanSide());
    }

    @ParameterizedTest(name = "{0}, seed {1}")
    @MethodSource("tessellationsAndSeeds")
    void chambersAreWalledFromEachOtherAndTheirDoorsJoinOnlyThem(Tessellation tessellation, long seed) {
        CellGraph graph = graph(tessellation, seed);
        Chambers chambers = chambers(graph);
        assertThat(chambers.size()).isGreaterThan(10);
        int[] core = new int[graph.size()];
        Arrays.fill(core, -1);
        for (int k = 0; k < chambers.size(); k++) {
            int chamber = k;
            assertThat(chambers.core(k).get(chambers.seed(k))).isTrue();
            assertThat(chambers.core(k).stream()).noneMatch(graph::onBorder);
            chambers.core(k).stream().forEach(cell -> {
                assertThat(core[cell]).as("cell %s in two cores", cell).isEqualTo(-1);
                core[cell] = chamber;
            });
        }
        for (int c = 0; c < graph.size(); c++) {
            for (int n : touching(graph, c)) {
                assertThat(core[c] < 0 || core[n] < 0 || core[c] == core[n])
                        .as("cells %s and %s of chambers %s and %s touch", c, n, core[c], core[n]).isTrue();
            }
        }
        assertThat(chambers.pairs()).isNotEmpty();
        for (Chambers.Pair pair : chambers.pairs()) {
            BitSet doors = chambers.doors(pair);
            assertThat(doors.stream()).allMatch(cell -> core[cell] < 0).noneMatch(graph::onBorder);
            doors.stream().forEach(cell -> assertThat(touching(graph, cell)).allMatch(
                    neighbour -> core[neighbour] < 0 || core[neighbour] == pair.lower()
                            || core[neighbour] == pair.upper()));
            BitSet open = chambers.core(pair.lower());
            open.or(chambers.core(pair.upper()));
            open.or(doors);
            assertThat(new OpenCells(graph, open).reachable(chambers.seed(pair.lower()))
                    .get(chambers.seed(pair.upper())))
                    .isTrue();
            assertThat(chambers.neighbours(pair.lower())).contains(pair.upper());
        }
    }

    @ParameterizedTest(name = "{0}, seed {1}")
    @MethodSource("tessellationsAndSeeds")
    void theBacktrackerMakesASpanningTreeOfTheBiggestGroup(Tessellation tessellation, long seed) {
        Chambers chambers = chambers(graph(tessellation, seed));
        List<Integer> group = chambers.biggestGroup();
        Set<Chambers.Pair> tree = new MazeGenerator(MazeGenerator.Settings.DEFAULT)
                .backtrack(chambers, group.getFirst(), new Chance(new SplittableRandom(seed)));

        assertThat(tree).hasSize(group.size() - 1).allMatch(pair -> chambers.pairs().contains(pair));
        // A tree of n - 1 edges that joins all n chambers has no cycle.
        BitSet joined = new BitSet();
        joined.set(group.getFirst());
        boolean grew = true;
        while (grew) {
            grew = false;
            for (Chambers.Pair p : tree) {
                if (joined.get(p.lower()) != joined.get(p.upper())) {
                    joined.set(p.lower());
                    joined.set(p.upper());
                    grew = true;
                }
            }
        }
        assertThat(joined.stream().boxed().toList()).containsExactlyInAnyOrderElementsOf(group);
    }

    @Test
    void withNoLoopsOnlyTheTreesDoorsOpenAndWithAllLoopsEveryDoorDoes() {
        CellGraph graph = graph(new Tessellation.Squares(), 4);
        Chambers chambers = chambers(graph);
        List<Integer> group = chambers.biggestGroup();
        BitSet cores = new BitSet();
        group.forEach(chamber -> cores.or(chambers.core(chamber)));

        BitSet none = new MazeGenerator(new MazeGenerator.Settings(4.0, 0.0)).carve(chambers,
                new Chance(new SplittableRandom(4)));
        BitSet all = new MazeGenerator(new MazeGenerator.Settings(4.0, 1.0)).carve(chambers,
                new Chance(new SplittableRandom(4)));

        // The same draws again: the start, then the tree.
        Chance replay = new Chance(new SplittableRandom(4));
        int start = group.get(replay.index(group.size()));
        BitSet treeDoors = (BitSet) cores.clone();
        new MazeGenerator(MazeGenerator.Settings.DEFAULT)
                .backtrack(chambers, start, replay)
                .forEach(pair -> treeDoors.or(chambers.doors(pair)));
        BitSet everyDoor = (BitSet) cores.clone();
        chambers.pairs().forEach(pair -> everyDoor.or(chambers.doors(pair)));

        assertThat(none).isEqualTo(treeDoors);
        assertThat(all).isEqualTo(everyDoor);
        assertThat(none.cardinality()).isLessThan(all.cardinality());
    }

    @Test
    void aMazeIsDrawnFromItsSeedAndLogsItsSettings() {
        CellGraph graph = graph(new Tessellation.Squares(), 5);
        MazeGenerator maze = new MazeGenerator(MazeGenerator.Settings.DEFAULT);
        Plan planWithSeed5 = maze.generate(graph, new Chance(new SplittableRandom(5)), 0.4);
        Plan planWithSeed5Again = maze.generate(graph, new Chance(new SplittableRandom(5)), 0.4);
        Plan planWithSeed6 = maze.generate(graph, new Chance(new SplittableRandom(6)), 0.4);

        assertThat(planWithSeed5).isEqualTo(planWithSeed5Again);
        assertThat(planWithSeed6.open()).isNotEqualTo(planWithSeed5.open());
        assertThat(maze.type()).isEqualTo("maze");
        assertThat(maze.params(0.4)).isEqualTo(Map.of("algorithm", "recursive-backtracker", "chamber", 4.0,
                "loops", 0.1, "clearance", 0.4));
    }

    @Test
    void settingsAreChecked() {
        assertThatThrownBy(() -> new MazeGenerator.Settings(2.9, 0.1)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new MazeGenerator.Settings(4.0, -0.1)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new MazeGenerator.Settings(4.0, 1.1)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void anAreaWithRoomForOneChamberHasNoMaze() {
        CellGraph graph = new Tessellation.Squares().make(4.0, 4.0, SIDE, new Chance(new SplittableRandom(1)));
        assertThatThrownBy(() -> new MazeGenerator(MazeGenerator.Settings.DEFAULT).generate(graph,
                new Chance(new SplittableRandom(1)), 0.4)).isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("chamber");
    }

    private static Set<Integer> touching(CellGraph graph, int cell) {
        Set<Position> corners = new HashSet<>(graph.polygon(cell));
        Set<Integer> touching = new HashSet<>();
        for (int c = 0; c < graph.size(); c++) {
            if (c != cell && graph.polygon(c).stream().anyMatch(corners::contains)) {
                touching.add(c);
            }
        }
        return touching;
    }
}
