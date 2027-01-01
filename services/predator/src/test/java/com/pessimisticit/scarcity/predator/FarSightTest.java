package com.pessimisticit.scarcity.predator;

import static com.pessimisticit.scarcity.predator.Den.HERO;
import static com.pessimisticit.scarcity.predator.Den.SELF;
import static com.pessimisticit.scarcity.predator.Den.beast;
import static com.pessimisticit.scarcity.predator.Den.hero;
import static com.pessimisticit.scarcity.predator.Den.hunter;
import static com.pessimisticit.scarcity.predator.Den.to;
import static org.assertj.core.api.Assertions.assertThat;

import com.pessimisticit.scarcity.controller.Choice.Situation;
import com.pessimisticit.scarcity.controller.TurnFrame;
import com.pessimisticit.scarcity.world.model.Area;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Factions;
import com.pessimisticit.scarcity.world.model.Memory;
import com.pessimisticit.scarcity.world.model.Mind;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.rules.AreaView;
import com.pessimisticit.scarcity.world.model.rules.LookRound;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** What a beast does about a foe far off on open floor, told as world tells it: by its own sight. */
class FarSightTest {

    private static final Position AT = new Position(0.5, 0.5);
    /** It has seen a foe just now, so it doesn't yell. */
    private static final Memory ALARMED =
            Memory.NONE.withMind(new Mind(Mind.Mode.HUNT, 0.0, null, null).alarmedAt(0.0));

    /** {@code self}'s turn on open floor with {@code others}, of which it is told what a look round perceives. */
    private static Situation open(Entity self, Entity... others) {
        LookRound look = new LookRound(self, 1.0, List.of(others), List.of());
        Map<String, Entity> told = new TreeMap<>();
        List.of(others).stream().filter(look::perceives).forEach(other -> told.put(other.id(), other));
        List<Entity> foes = List.copyOf(told.values());
        told.put(self.id(), self);
        return new Situation(new TurnFrame(Den.AREA, self.id(), 1, 1.0), self,
                AreaView.of(Den.AREA, new Area("field", 1.0), told, Map.of()), Factions.standard(),
                look.sight().remembered(ALARMED, foes, 1.0));
    }

    /** At 9 m a jackal is as far as a dart is thrown from. */
    @ParameterizedTest
    @CsvSource({"wolf, 11.0", "lynx, 11.0", "jackal, 9.0"})
    void itClosesInOnAFoeItSeesFarOff(String species, double away) {
        Entity self = beast(species, SELF, AT, 1.0);
        Situation turn = open(self, hero(new Position(AT.x() + away, AT.y())));
        assertThat(turn.memory().lastSeen()).extracting(last -> last.entity()).containsExactly(HERO);
        assertThat(to(hunter(1).plan(turn)).x()).isGreaterThan(AT.x());
    }

    @ParameterizedTest
    @CsvSource({"wolf, 13.0", "jackal, 11.0"})
    void oneBeyondItsSightChangesNothing(String species, double away) {
        Entity self = beast(species, SELF, AT, 1.0);
        Situation turn = open(self, hero(new Position(AT.x() + away, AT.y())));
        assertThat(turn.areaView().entities()).containsOnlyKeys(SELF);
        assertThat(hunter(1).plan(turn).actionSpec()).isEqualTo(hunter(1).plan(open(self)).actionSpec());
    }
}
