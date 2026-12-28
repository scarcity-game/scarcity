package com.pessimisticit.scarcity.world.model.rules;

import static org.assertj.core.api.Assertions.assertThat;

import com.pessimisticit.scarcity.world.model.Cell;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.Prototypes;
import com.pessimisticit.scarcity.world.model.Scenery;
import com.pessimisticit.scarcity.world.model.Shape;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Line of sight: past walls, round corners, within a distance, and what is close enough to feel. */
class SightTest {

    /** A wall at x 2 to 2.5, from y = 0 up: its lower corner is (2, 0). */
    private static final Shape.Polygon WALL = box(2.0, 0.0, 2.5, 10.0);

    private static Shape.Polygon box(double x0, double y0, double x1, double y1) {
        return new Shape.Polygon(List.of(new Position(x0, y0), new Position(x1, y0), new Position(x1, y1),
                new Position(x0, y1)));
    }

    private static Entity goblin(double x, double y) {
        return Prototypes.standard().get("goblin").withPosition(new Position(x, y)).withRadius(0.25);
    }

    private static boolean perceives(Entity viewer, Entity other, Shape.Polygon... walls) {
        return new Sight(viewer, 8.0, List.of(walls)).perceives(other);
    }

    @Test
    void aWallHidesWhatIsBehindItBothWays() {
        Entity left = goblin(0.0, 3.0);
        Entity right = goblin(4.0, 3.0);
        assertThat(perceives(left, right)).isTrue();
        assertThat(perceives(left, right, WALL)).isFalse();
        assertThat(perceives(right, left, WALL)).isFalse();
    }

    @Test
    void aSideShowingRoundACornerIsSeen() {
        Entity viewer = goblin(0.0, 0.05);
        assertThat(perceives(viewer, goblin(5.0, 0.05), WALL)).as("its lower side shows").isTrue();
        assertThat(perceives(viewer, goblin(5.0, 1.0), WALL)).as("all of it is behind").isFalse();
    }

    @Test
    void aStatueIsSeenAndHidesWhatIsBehindIt() {
        Entity statue = Scenery.of(Scenery.STATUE).withPosition(new Position(3.0, 0.0));
        Entity lamp = Scenery.of(Scenery.WALL_LAMP).withPosition(new Position(3.0, 0.0));
        Entity behind = goblin(5.0, 0.0);
        assertThat(sees(statue, statue)).isTrue();
        assertThat(sees(behind, statue)).isFalse();
        assertThat(sees(goblin(5.0, 2.0), statue)).as("beside it").isTrue();
        assertThat(sees(behind, lamp)).isTrue();
        assertThat(sees(statue, statue, goblin(1.5, 0.0))).as("a creature hides nothing").isTrue();
    }

    private static boolean sees(Entity other, Entity... there) {
        return new LookRound(goblin(0.0, 0.0), 8.0, 0.0, List.of(there), List.of()).perceives(other);
    }

    @Test
    void nothingBeyondTheDistanceIsSeen() {
        assertThat(perceives(goblin(0.0, 0.0), goblin(8.0, 0.0))).isTrue();
        assertThat(perceives(goblin(0.0, 0.0), goblin(8.01, 0.0))).isFalse();
    }

    @Test
    void whatTouchesItIsFeltThroughAWallAndInTheDark() {
        Shape.Polygon thin = box(0.29, -5.0, 0.30, 5.0);
        Entity viewer = goblin(0.0, 0.0);
        assertThat(perceives(viewer, goblin(0.59, 0.0), thin)).as("a gap of 0.09 m").isTrue();
        assertThat(perceives(viewer, goblin(0.61, 0.0), thin)).as("a gap of 0.11 m").isFalse();
        assertThat(new Sight(viewer, 0.0, List.of()).perceives(goblin(0.5, 0.0))).isTrue();
    }

    @Test
    void aMobAgainstAWallSeesAlongIt() {
        Entity viewer = goblin(1.75, 1.0);
        assertThat(perceives(viewer, goblin(1.75, 6.0), WALL)).isTrue();
        assertThat(perceives(viewer, goblin(2.75, 6.0), WALL)).isFalse();
    }

    private static Cell cell(Cell.Kind kind, Shape.Polygon outline) {
        List<Cell.Neighbour> none = Collections.nCopies(4, new Cell.Neighbour(null, null));
        return Cell.of(null, kind, outline.vertices(), none, kind.open() ? 0.5 : null);
    }

    private static boolean perceives(Cell cell, Shape.Polygon... walls) {
        return new Sight(goblin(0.0, 3.0), 8.0, List.of(walls)).perceives(cell);
    }

    @Test
    void aWallCellIsSeenButTheFloorBehindItIsNot() {
        assertThat(perceives(cell(Cell.Kind.WALL, WALL), WALL)).as("its face").isTrue();
        assertThat(perceives(cell(Cell.Kind.FLOOR, box(1.0, 2.5, 2.0, 3.5)), WALL)).as("before it").isTrue();
        Cell behind = cell(Cell.Kind.FLOOR, box(2.5, 2.5, 3.5, 3.5));
        assertThat(perceives(behind, WALL)).isFalse();
        assertThat(perceives(behind)).isTrue();
    }

    @Test
    void aCellPartlyBehindACornerIsSeenAndOneTooFarIsNot() {
        assertThat(perceives(cell(Cell.Kind.FLOOR, box(2.5, -3.0, 3.5, 0.0)), WALL)).isTrue();
        assertThat(perceives(cell(Cell.Kind.FLOOR, box(-9.5, 2.5, -8.5, 3.5)))).isFalse();
    }

    @Test
    void twoInTheSamePlacePerceiveEachOther() {
        assertThat(perceives(goblin(1.0, 1.0), goblin(1.0, 1.0), WALL)).isTrue();
    }
}
