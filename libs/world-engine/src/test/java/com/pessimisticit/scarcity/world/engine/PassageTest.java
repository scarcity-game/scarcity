package com.pessimisticit.scarcity.world.engine;

import static com.pessimisticit.scarcity.world.engine.Room.ORBITER;
import static com.pessimisticit.scarcity.world.engine.Room.RAT;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Materials;
import com.pessimisticit.scarcity.world.model.Position;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * A body wider than the area's passage goes past walls as if it were that wide (docs/areas.md, "Too big for an area").
 */
class PassageTest {

    private static final double GIANT = 0.85;

    /** A giant at (8, 4), and west of it, from x = 6 to 6.2, two walls with a gap of 0.8 m between them. */
    private static Store gap(Double passage) {
        return new Store(Room.area(0.0).withPassage(passage))
                .put(ORBITER, Room.orbiter().withRadius(GIANT).withSpeed(1.0))
                .put("entity:00000000-0000-4000-8000-0000000000c1", wall(0.0, 3.6))
                .put("entity:00000000-0000-4000-8000-0000000000c2", wall(4.4, 8.0));
    }

    private static Entity wall(double minY, double maxY) {
        return Materials.standard().get("granite").wall(List.of(new Position(6.0, minY), new Position(6.2, minY),
                new Position(6.2, maxY), new Position(6.0, maxY)));
    }

    private static double steppedTo(Store store) {
        store.advance(Room.intent(Room.stepTo(4.0, 4.0)), new ScriptedRandom());
        return store.state(ORBITER).position().x();
    }

    @Test
    void aGiantPassesAGapTheAreaWasMadeFor() {
        assertThat(steppedTo(gap(0.3))).isCloseTo(4.0, within(1e-9));
    }

    @Test
    void withNoPassageOrAWiderOneTheGapStopsIt() {
        assertThat(steppedTo(gap(null))).isGreaterThan(6.2);
        assertThat(steppedTo(gap(1.2))).isGreaterThan(6.2);
    }

    @Test
    void aCreatureInItsWayMeetsItsWholeBody() {
        Store store = gap(0.3).put(RAT, Room.rat(null).withRadius(0.25).withPosition(new Position(4.5, 4.0)));
        assertThat(steppedTo(store)).isCloseTo(4.5 + 0.25 + GIANT, within(1e-9));
    }
}
