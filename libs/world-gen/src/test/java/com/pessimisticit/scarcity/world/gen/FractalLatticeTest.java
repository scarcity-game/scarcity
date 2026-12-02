package com.pessimisticit.scarcity.world.gen;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.offset;

import com.pessimisticit.scarcity.world.model.Position;
import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;
import java.util.stream.LongStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

/** The fractalizing truncated trihexagonal tiling: exact regular tiles of one edge that cover the plane (#596). */
class FractalLatticeTest {

    private static final double W = 40.0;
    private static final double H = 30.0;
    private static final double ROOT3 = Math.sqrt(3.0);

    static LongStream seeds() {
        return LongStream.range(0, 20);
    }

    private static List<Position> scaled(List<Cyclotomic> tile, double factor) {
        List<Position> polygon = new ArrayList<>();
        tile.forEach(corner -> polygon.add(new Position(corner.x() * factor, corner.y() * factor)));
        return polygon;
    }

    @Test
    void thePeriodHolds765TilesOfTheFourKinds() {
        List<List<Cyclotomic>> tiles = FractalMotif.tiles();
        assertThat(tiles).hasSize(765);
        assertThat(tiles.stream().filter(t -> t.size() == 3).count()).isEqualTo(342);
        assertThat(tiles.stream().filter(t -> t.size() == 4).count()).isEqualTo(288);
        assertThat(tiles.stream().filter(t -> t.size() == 6).count()).isEqualTo(75);
        assertThat(tiles.stream().filter(t -> t.size() == 12).count()).isEqualTo(60);
    }

    @Test
    void everyTileIsRegularWithEdgeOneAndCounterClockwise() {
        for (List<Cyclotomic> tile : FractalMotif.tiles()) {
            int n = tile.size();
            double angle = Math.PI * (n - 2) / n;
            for (int i = 0; i < n; i++) {
                Cyclotomic a = tile.get(i);
                Cyclotomic b = tile.get((i + 1) % n);
                Cyclotomic c = tile.get((i + 2) % n);
                assertThat(Math.hypot(b.x() - a.x(), b.y() - a.y())).isCloseTo(1.0, offset(1e-12));
                double ux = a.x() - b.x();
                double uy = a.y() - b.y();
                double vx = c.x() - b.x();
                double vy = c.y() - b.y();
                assertThat(Math.atan2(ux * vy - uy * vx, ux * vx + uy * vy)).isCloseTo(-angle, offset(1e-12));
            }
        }
    }

    @Test
    void thePeriodsTilesAddUpToThePeriodsArea() {
        double total = 0.0;
        for (List<Cyclotomic> tile : FractalMotif.tiles()) {
            total += Geometry.area(scaled(tile, 1.0));
        }
        assertThat(total).isCloseTo(FractalMotif.PERIOD * FractalMotif.PERIOD * ROOT3 / 2, offset(1e-9));
    }

    @Test
    void theLatticeVectorsAreAPeriodLongAtSixtyDegrees() {
        Cyclotomic first = FractalMotif.lattice(1, 0);
        Cyclotomic second = FractalMotif.lattice(0, 1);
        assertThat(first.x()).isCloseTo(FractalMotif.PERIOD, offset(1e-12));
        assertThat(first.y()).isCloseTo(0.0, offset(1e-12));
        assertThat(Math.hypot(second.x(), second.y())).isCloseTo(FractalMotif.PERIOD, offset(1e-12));
        assertThat(Math.atan2(second.y(), second.x())).isCloseTo(Math.PI / 3, offset(1e-12));
    }

    @ParameterizedTest
    @MethodSource("seeds")
    void theCellsFillTheBoxEdgeToEdge(long seed) {
        CellGraph graph = new Tessellation.Fractalizing().make(W, H, 1.0, new Recorder(new SplittableRandom(seed)));
        double total = 0.0;
        for (int c = 0; c < graph.size(); c++) {
            assertThat(Geometry.area(graph.polygon(c))).isPositive();
            total += Geometry.area(graph.polygon(c));
        }
        assertThat(total).isCloseTo(W * H, offset(1e-6));
        assertThat(graph.size()).isGreaterThan(600);
    }

    @Test
    void theMeanTileAreaIsTheSideSquared() {
        double sum = 0.0;
        for (List<Cyclotomic> tile : FractalMotif.tiles()) {
            sum += Geometry.area(scaled(tile, Tessellation.Fractalizing.EDGE));
        }
        assertThat(sum / FractalMotif.tiles().size()).isCloseTo(1.0, offset(1e-9));
    }

    @Test
    void sameSeedSameGraphAndTheOriginDrawsAreRecorded() {
        Recorder one = new Recorder(new SplittableRandom(3));
        Recorder two = new Recorder(new SplittableRandom(3));
        CellGraph a = new Tessellation.Fractalizing().make(W, H, 1.0, one);
        CellGraph b = new Tessellation.Fractalizing().make(W, H, 1.0, two);
        assertThat(a.size()).isEqualTo(b.size());
        for (int c = 0; c < a.size(); c++) {
            assertThat(a.polygon(c)).isEqualTo(b.polygon(c));
            assertThat(a.neighbours(c)).isEqualTo(b.neighbours(c));
        }
        assertThat(one.draws()).extracting(Recorder.Named::name)
                .containsExactly("fractalizing.origin.x", "fractalizing.origin.y");
    }
}
