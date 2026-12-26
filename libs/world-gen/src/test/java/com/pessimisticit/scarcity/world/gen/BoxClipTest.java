package com.pessimisticit.scarcity.world.gen;

import static org.assertj.core.api.Assertions.assertThat;

import com.pessimisticit.scarcity.world.model.Position;
import java.util.List;
import org.junit.jupiter.api.Test;

class BoxClipTest {

    private static final BoxClip BOX = new BoxClip(4, 3);

    private static List<Position> rect(double x0, double y0, double x1, double y1) {
        return List.of(new Position(x0, y0), new Position(x1, y0), new Position(x1, y1), new Position(x0, y1));
    }

    @Test
    void aPolygonInsideTheBoxIsKeptAsItIs() {
        List<Position> inside = rect(1, 1, 2, 2);
        assertThat(BOX.clip(inside)).isEqualTo(inside);
    }

    @Test
    void aPolygonOutsideTheBoxIsNull() {
        assertThat(BOX.clip(rect(5, 5, 6, 6))).isNull();
    }

    @Test
    void aPolygonOverASideIsCutAtTheSideExactly() {
        assertThat(BOX.clip(rect(-1, 1, 1, 2))).containsExactly(new Position(0.0, 1.0),
                new Position(1.0, 1.0), new Position(1.0, 2.0), new Position(0.0, 2.0));
    }

    @Test
    void aPolygonOverACornerIsCutOnBothSides() {
        assertThat(BOX.clip(rect(3, 2, 5, 4))).containsExactly(new Position(3.0, 2.0),
                new Position(4.0, 2.0), new Position(4.0, 3.0), new Position(3.0, 3.0));
    }

    @Test
    void aPolygonTouchingTheBoxAtAnEdgeOrPointHasNoAreaAndIsDropped() {
        assertThat(BOX.clip(rect(4, 0, 5, 1))).isNull();
        assertThat(BOX.clip(rect(4, 3, 5, 4))).isNull();
    }

    @Test
    void twoCellsSharingAnEdgeThatCrossesASideGetTheIdenticalPoint() {
        // The shared edge runs from outsidePoint to insidePoint; each cell lists it in the opposite direction.
        Position outsidePoint = new Position(-0.3, 0.1);
        Position insidePoint = new Position(0.7, 0.9);
        List<Position> left = List.of(outsidePoint, insidePoint, new Position(-1.0, 1.0));
        List<Position> right = List.of(insidePoint, outsidePoint, new Position(2.0, -5.0));
        Position fromLeft = onSideBetween(BOX.clip(left), 0.1, 0.9);
        Position fromRight = onSideBetween(BOX.clip(right), 0.1, 0.9);
        assertThat(fromLeft).isEqualTo(fromRight);
    }

    /** The one vertex on the side x = 0 with y between the two. */
    private static Position onSideBetween(List<Position> polygon, double yLow, double yHigh) {
        List<Position> found = polygon.stream()
                .filter(vertex -> vertex.x() == 0.0 && vertex.y() > yLow && vertex.y() < yHigh)
                .toList();
        assertThat(found).hasSize(1);
        return found.getFirst();
    }
}
