package com.pessimisticit.scarcity.world.play;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import com.pessimisticit.scarcity.world.model.Area;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Materials;
import com.pessimisticit.scarcity.world.model.Mob;
import com.pessimisticit.scarcity.world.model.Player;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.rules.AreaView;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** Where the way up to a creature is cut. */
class ApproachTest {

    private static final String AREA = "area:00000000-0000-4000-8000-000000000002";
    private static final String ME = "entity:00000000-0000-4000-8000-000000000001";
    private static final String GOBLIN = "entity:00000000-0000-4000-8000-000000000002";
    private static final String WALL = "entity:00000000-0000-4000-8000-000000000003";

    private static Entity goblin(double x, double y, double radius) {
        return new Mob("goblin", "goblin").withPosition(new Position(x, y)).withRadius(radius).withId(GOBLIN);
    }

    /** From (0, 0) with radius 0.25. */
    private static Approach approach(Entity target, double gap, Entity... walls) {
        Entity me = new Player("human", "me").withPosition(new Position(0.0, 0.0)).withRadius(0.25).withId(ME);
        Map<String, Entity> entities = walls.length == 0 ? Map.of(ME, me, GOBLIN, target)
                : Map.of(ME, me, GOBLIN, target, WALL, walls[0]);
        AreaView shown = AreaView.of(AREA, new Area("Test", 0.0).withId(AREA), entities);
        return new Approach(new Walker(shown, ME), target, gap);
    }

    private static Entity wall(double x0, double y0, double x1, double y1) {
        return Materials.standard().get("granite").wall(List.of(new Position(x0, y0), new Position(x1, y0),
                new Position(x1, y1), new Position(x0, y1))).withId(WALL);
    }

    @Test
    void itLeavesTheGapBetweenTheEdgesWhateverTheSizes() {
        List<Position> cut = approach(goblin(0.0, 6.0, 1.0), 0.27).cut(List.of(new Position(0.0, 6.0)));
        assertThat(cut).hasSize(1);
        assertThat(cut.getFirst().x()).isCloseTo(0.0, within(1e-12));
        assertThat(cut.getFirst().y()).isCloseTo(6.0 - 1.0 - 0.25 - 0.27, within(1e-12));
    }

    @Test
    void itDropsTheLegsThatNeedntBeTaken() {
        List<Position> cut = approach(goblin(5.0, 0.0, 0.25), 0.9).cut(List.of(new Position(0.0, 4.0),
                new Position(5.0, 4.0), new Position(5.0, 0.5), new Position(5.0, 0.0)));
        assertThat(cut).hasSize(3);
        assertThat(cut.getLast().y()).isCloseTo(1.4, within(1e-12));
    }

    @Test
    void itGoesRoundAWallItCouldReachOverToTheFirstPointWithNoneBetween() {
        // Up beside the wall, over its top at y 1, and down to the goblin at (1.4, 0): near enough all the way.
        Approach approach = approach(goblin(1.4, 0.0, 0.25), 3.0, wall(0.6, -2.0, 0.8, 1.0));
        List<Position> cut = approach.cut(List.of(new Position(0.0, 3.0), new Position(1.4, 3.0)));
        assertThat(cut).hasSize(1);
        // The line from (1.4, 0) by the wall's near corner (0.8, 1) meets x 0 at y 7/3.
        assertThat(cut.getFirst().y()).isCloseTo(7.0 / 3.0, within(1e-6));
    }

    @Test
    void aWayThatNeverIsNearEnoughStaysWhole() {
        List<Position> legs = List.of(new Position(0.0, 3.0), new Position(3.0, 3.0));
        assertThat(approach(goblin(8.0, 0.0, 0.25), 1.0).cut(legs)).isEqualTo(legs);
    }
}
