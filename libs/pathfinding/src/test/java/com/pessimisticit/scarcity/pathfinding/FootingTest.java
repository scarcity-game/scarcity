package com.pessimisticit.scarcity.pathfinding;

import static com.pessimisticit.scarcity.pathfinding.PathfinderTest.DIVER;
import static com.pessimisticit.scarcity.pathfinding.PathfinderTest.assertEveryLegIsClear;
import static com.pessimisticit.scarcity.pathfinding.PathfinderTest.bare;
import static com.pessimisticit.scarcity.pathfinding.PathfinderTest.diverAt;
import static com.pessimisticit.scarcity.pathfinding.PathfinderTest.room;
import static com.pessimisticit.scarcity.pathfinding.PathfinderTest.wall;
import static org.assertj.core.api.Assertions.assertThat;

import com.pessimisticit.scarcity.world.gen.Layout;
import com.pessimisticit.scarcity.world.model.Cell;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.rules.AreaView;
import java.util.List;
import java.util.SplittableRandom;
import org.assertj.core.data.Offset;
import org.junit.jupiter.api.Test;

/** Where the diver, radius 0.3, stands for a point picked in the 10 x 8 room. */
class FootingTest {

    private static final Offset<Double> ROUNDING = Offset.offset(1e-6);

    @Test
    void aPointWithRoomRoundItIsTakenAsItIs() {
        Position picked = new Position(8.0, 0.3);
        assertThat(new Footing(room(diverAt(2.0, 2.0)), DIVER).at(picked)).contains(picked);
    }

    @Test
    void aPointTooNearAWallOrACornerIsMovedOffIt() {
        Footing footing = new Footing(room(diverAt(2.0, 2.0)), DIVER);

        Position offWall = footing.at(new Position(8.0, 0.01)).orElseThrow();
        assertThat(offWall.x()).isCloseTo(8.0, ROUNDING);
        assertThat(offWall.y()).isCloseTo(0.35, ROUNDING);

        Position offCorner = footing.at(new Position(9.99, 0.02)).orElseThrow();
        assertThat(offCorner.x()).isCloseTo(9.65, ROUNDING);
        assertThat(offCorner.y()).isCloseTo(0.35, ROUNDING);
    }

    @Test
    void aPointInRockOrOutsideHasNone() {
        for (AreaView view : List.of(room(diverAt(2.0, 2.0), wall(4.0, 4.0, 6.0, 6.0)),
                bare(diverAt(2.0, 2.0), wall(4.0, 4.0, 6.0, 6.0)))) {
            assertThat(new Footing(view, DIVER).at(new Position(5.0, 5.0))).isEmpty();
        }
        Footing footing = new Footing(room(diverAt(2.0, 2.0)), DIVER);
        assertThat(footing.at(new Position(500.0, 5.0))).isEmpty();
        assertThat(footing.at(new Position(1e300, -1e300))).isEmpty();
    }

    @Test
    void anyPointOfALevelsFloorIsWalkedToWithoutATouch() {
        Layout layout = CellPathTest.squares(7);
        AreaView view = CellPathTest.level(layout);
        SplittableRandom random = new SplittableRandom(3);
        List<Cell> floor = layout.cells().stream().filter(cell -> cell.kind().open()).toList();
        for (int i = 0; i < 200; i++) {
            Cell cell = floor.get(random.nextInt(floor.size()));
            Position corner = cell.polygon().get(random.nextInt(cell.polygon().size()));
            Position picked = Geometry.toward(corner, cell.position(), 0.02);
            Position stand = new Footing(view, DIVER).at(picked).orElseThrow();
            assertEveryLegIsClear(view, Pathfinder.path(view, DIVER, stand).orElseThrow());
        }
    }
}
