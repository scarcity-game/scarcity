package com.pessimisticit.scarcity.world.gen;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.Segment;
import java.util.BitSet;
import java.util.Comparator;
import java.util.List;
import java.util.SplittableRandom;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** {@link Fortress}es in caves (#1699), over many seeds and passer widths. */
class FortressTest {

    /** The box for cells of 1 m; bigger cells have a bigger one. */
    private static final double W = 46.0;
    private static final double H = 42.0;

    /** A fortress, its graph and the cave round it with {@code plan}'s stairs, as {@link WorldGen} makes them. */
    private record Made(Fortress fortress, CellGraph graph, Plan plan, double need) {

        static Made of(long seed, double passer) {
            double side = Math.max(Fortress.leastSide(passer), 1.25 * WorldGen.cellSize(passer) * (seed % 2));
            double width = W * Math.max(1.0, side);
            double height = H * Math.max(1.0, side);
            Chance chance = new Chance(new SplittableRandom(seed));
            List<Position> box = List.of(new Position(0.0, 0.0), new Position(width, 0.0),
                    new Position(width, height), new Position(0.0, height));
            Fortress fortress = Fortress.fit(box, side, passer, chance).orElseThrow();
            Tessellation outer = seed % 4 < 2 ? Tessellation.Penrose.DEFAULT : Tessellation.Voronoi.DEFAULT;
            CellGraph graph = fortress.tessellation(outer).make(width, height, side, chance);
            double need = passer + WorldGen.MARGIN;
            Plan plan = new CaveGenerator(CaveGenerator.Settings.DEFAULT, fortress).generate(graph, chance, need);
            return new Made(fortress, graph, new MoreStairs(graph, plan, need).upTo(2, 2), need);
        }

        boolean inside(int cell) {
            return fortress.patch().covers(graph.centroid(cell));
        }

        int nearest(Position position) {
            return IntStream.range(0, graph.size()).boxed()
                    .min(Comparator.comparingDouble(cell -> graph.centroid(cell).distanceTo(position))).orElseThrow();
        }

        boolean inGate(Fortress.Gate gate, int cell) {
            double edge = fortress.hexes().edge();
            return new Segment(gate.mouth().toward(gate.out(), edge), gate.within())
                    .distance(graph.centroid(cell)) <= 1.5 * edge;
        }
    }

    @ParameterizedTest
    @CsvSource({"0.3, 200", "0.45, 60", "0.7, 60", "1.0, 40", "1.5, 40"})
    void oneWallWithGatesAndRoomsThePasserReaches(double passer, int seeds) {
        for (long seed = 0; seed < seeds; seed++) {
            Made made = Made.of(seed, passer);
            assertGates(made, seed);
            assertWall(made, seed);
            assertRooms(made, seed);
            assertStairs(made, seed);
        }
    }

    private static void assertGates(Made made, long seed) {
        List<Integer> sides = made.fortress().gates().stream().map(Fortress.Gate::side).toList();
        int corners = made.fortress().patch().corners().size();
        assertThat(corners).as("seed %d", seed).isIn(6, 8);
        assertThat(sides).as("seed %d", seed).hasSizeBetween(2, 3).doesNotHaveDuplicates()
                .allSatisfy(side -> assertThat(sides).doesNotContain((side + 1) % corners));
    }

    /** The only ways between the cave and the fortress are its gates, and every gate is one. */
    private static void assertWall(Made made, long seed) {
        BitSet open = made.plan().open();
        List<Integer> ways = open.stream().filter(made::inside)
                .filter(cell -> made.graph().neighbours(cell).stream()
                        .anyMatch(next -> open.get(next) && !made.inside(next)))
                .boxed().toList();
        assertThat(ways).as("seed %d", seed).allMatch(cell -> made.fortress().gates().stream()
                .anyMatch(gate -> made.inGate(gate, cell)));
        assertThat(made.fortress().gates()).as("seed %d", seed)
                .allMatch(gate -> ways.stream().anyMatch(cell -> made.inGate(gate, cell)));
    }

    /** A hall and four rooms at least, and the passer goes from each gate to every whole hexagon of each. */
    private static void assertRooms(Made made, long seed) {
        Fortress fortress = made.fortress();
        Navigation navigation = new Navigation(made.graph(), made.plan().open(), made.need());
        List<Integer> within = fortress.gates().stream().map(gate -> made.nearest(gate.within())).toList();
        BitSet region = navigation.region(within.getFirst());
        assertThat(within).as("seed %d: gates", seed).allMatch(region::get);
        double whole = (Fortress.WALL + 0.86) * fortress.hexes().edge();
        List<Hexes.Hex> hexes = fortress.rooms().of().keySet().stream()
                .filter(hex -> fortress.patch().distance(fortress.hexes().centre(hex)) >= whole).toList();
        assertThat(hexes.stream().map(fortress.rooms().of()::get).distinct().count()).as("seed %d: rooms", seed)
                .isGreaterThanOrEqualTo(5);
        assertThat(hexes).as("seed %d", seed)
                .allMatch(hex -> region.get(made.nearest(fortress.hexes().centre(hex))));
    }

    /** The stairs are outside, and joined by ways that don't go through the fortress. */
    private static void assertStairs(Made made, long seed) {
        BitSet outside = made.plan().open();
        outside.stream().filter(made::inside).forEach(outside::clear);
        BitSet region = new Navigation(made.graph(), outside, made.need()).region(made.plan().up());
        assertThat(made.plan().ups()).as("seed %d", seed).allMatch(region::get);
        assertThat(made.plan().downs()).as("seed %d", seed).allMatch(region::get);
        assertThat(made.plan().spawns()).as("seed %d", seed).isNotEmpty().noneMatch(made::inside);
    }

    @Test
    void noFortressFitsASmallAreaAndNarrowCellsAreRefused() {
        List<Position> small = List.of(new Position(0.0, 0.0), new Position(20.0, 0.0), new Position(20.0, 15.0),
                new Position(0.0, 15.0));
        Chance chance = new Chance(new SplittableRandom(0));
        assertThat(Fortress.fit(small, 1.0, 0.3, chance)).isEmpty();
        assertThatThrownBy(() -> Fortress.fit(small, 0.8, 0.3, chance)).isInstanceOf(IllegalArgumentException.class);
    }
}
