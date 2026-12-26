package com.pessimisticit.scarcity.world.gen;

import static org.assertj.core.api.Assertions.assertThat;

import com.pessimisticit.scarcity.world.model.Cell;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.mesh.CellMesh;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.LongStream;
import org.assertj.core.data.Offset;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

/** The Penrose rhomb tiling: two rhombs, edge to edge, filling the box, aperiodic. */
class PenroseGraphTest {

    private static final double W = 24.0;
    private static final double H = 18.0;
    private static final double EDGE = 0.8;
    private static final double PHI = (1 + Math.sqrt(5)) / 2;

    static LongStream seeds() {
        return LongStream.range(0, 40);
    }

    private static PenroseGraph graph(long seed) {
        return new PenroseGraph(W, H, EDGE, new Chance(new SplittableRandom(seed)));
    }

    private static double area(List<Position> polygon) {
        double twice = 0.0;
        for (int i = 0; i < polygon.size(); i++) {
            Position first = polygon.get(i);
            Position second = polygon.get((i + 1) % polygon.size());
            twice += first.x() * second.y() - second.x() * first.y();
        }
        return twice / 2;
    }

    @ParameterizedTest
    @MethodSource("seeds")
    void theRhombsFillTheBoxEdgeToEdge(long seed) {
        PenroseGraph graph = graph(seed);
        double total = 0.0;
        List<CellMesh.Piece> pieces = new ArrayList<>();
        for (int c = 0; c < graph.size(); c++) {
            assertThat(area(graph.polygon(c))).as("counter-clockwise").isPositive();
            total += area(graph.polygon(c));
            pieces.add(new CellMesh.Piece(graph.polygon(c), !graph.onBorder(c)));
        }
        assertThat(total).isCloseTo(W * H, Offset.offset(1e-6));
        // The mesh refuses overlaps; every edge between cells is shared whole (no T-junction).
        AtomicInteger counter = new AtomicInteger(0);
        List<Cell> cells = CellMesh.generate(pieces,
                () -> "cell:00000000-0000-4000-8000-%012d".formatted(counter.incrementAndGet())).cells();
        assertThat(cells).hasSize(graph.size());
        for (int c = 0; c < graph.size(); c++) {
            assertThat(graph.neighbours(c)).doesNotContain(c);
        }
    }

    @Test
    void insideTheBoxThereAreTwoRhombsThickAndThinInTheGoldenRatio() {
        PenroseGraph graph = graph(7);
        Map<String, Integer> kinds = new HashMap<>();
        for (int c = 0; c < graph.size(); c++) {
            List<Position> polygon = graph.polygon(c);
            if (graph.onBorder(c) || polygon.size() != 4) {
                continue;
            }
            for (int i = 0; i < 4; i++) {
                assertThat(polygon.get(i).distanceTo(polygon.get((i + 1) % 4))).isCloseTo(EDGE, Offset.offset(1e-9));
            }
            double polygonArea = area(polygon);
            String kind;
            double thickTarget = EDGE * EDGE * Math.sin(Math.toRadians(72));
            double thinTarget = EDGE * EDGE * Math.sin(Math.toRadians(36));
            if (Math.abs(polygonArea - thickTarget) < 1e-9) {
                kind = "thick";
            } else if (Math.abs(polygonArea - thinTarget) < 1e-9) {
                kind = "thin";
            } else {
                kind = "other";
            }
            kinds.merge(kind, 1, Integer::sum);
        }
        assertThat(kinds).doesNotContainKey("other");
        assertThat((double) kinds.get("thick") / kinds.get("thin")).isCloseTo(PHI, Offset.offset(0.15));
    }

    @Test
    void theOffsetsAndRotationAreDrawnSoSeedsDiffer() {
        assertThat(graph(3).polygon(0)).isEqualTo(graph(3).polygon(0));
        assertThat(graph(3).polygon(0)).isNotEqualTo(graph(4).polygon(0));
    }

    @Test
    void noTranslationMapsTheTilingOntoItself() {
        // Aperiodic: the vectors between thick rhombs of one orientation never repeat as a lattice.
        // A weak check: no shift that maps one such rhomb onto another maps them all.
        PenroseGraph graph = graph(11);
        List<Position> centres = new ArrayList<>();
        for (int c = 0; c < graph.size(); c++) {
            if (!graph.onBorder(c)) {
                centres.add(graph.centroid(c));
            }
        }
        Position mid = centres.get(centres.size() / 2);
        int periodic = 0;
        for (Position other : centres.subList(0, 200)) {
            double dx = other.x() - mid.x();
            double dy = other.y() - mid.y();
            if (dx == 0 && dy == 0) {
                continue;
            }
            boolean all = centres.stream()
                    .filter(centre -> centre.x() + dx > 2 && centre.x() + dx < W - 2
                            && centre.y() + dy > 2 && centre.y() + dy < H - 2)
                    .allMatch(centre -> centres.stream().anyMatch(candidate -> candidate.distanceTo(
                            new Position(centre.x() + dx, centre.y() + dy)) < 1e-6));
            periodic += all ? 1 : 0;
        }
        assertThat(periodic).isZero();
    }
}
