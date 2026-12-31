package com.pessimisticit.scarcity.grazer;

import static org.assertj.core.api.Assertions.assertThat;

import com.pessimisticit.scarcity.behaviour.TestBehaviours;
import com.pessimisticit.scarcity.controller.Choice.Plan;
import com.pessimisticit.scarcity.controller.Choice.Situation;
import com.pessimisticit.scarcity.controller.TurnFrame;
import com.pessimisticit.scarcity.world.model.Area;
import com.pessimisticit.scarcity.world.model.Compass;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Factions;
import com.pessimisticit.scarcity.world.model.LastSeen;
import com.pessimisticit.scarcity.world.model.Memory;
import com.pessimisticit.scarcity.world.model.Mind;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.UnseenAttack;
import com.pessimisticit.scarcity.world.model.WorldJson;
import com.pessimisticit.scarcity.world.model.rules.AreaView;
import com.pessimisticit.scarcity.world.model.rules.Step;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** A creature that wanders until it is confronted: a boar fights then, a stag flees. */
class GrazerTest {

    private static final Position HERE = new Position(5.0, 5.0);

    /** What {@code self} may do about a hero {@code away} metres east of it, in the open. */
    private static List<Plan> options(Entity self, double away) {
        Entity hero = Meadow.hero(new Position(HERE.x() + away, HERE.y()));
        AreaView view = AreaView.of(Meadow.AREA, new Area("room", 10.0),
                Map.of(Meadow.SELF, self, Meadow.HERO, hero));
        Memory memory = new Memory(List.of(new LastSeen(Meadow.HERO, hero.position(), 10.0)), null);
        TestBehaviours settings = new TestBehaviours("behaviours.contemplate.share=0", "controller.weights.yell=0");
        return new Grazer().intelligence(settings.drawing(new SplittableRandom(1)))
                .options(new Situation(new TurnFrame(Meadow.AREA, Meadow.SELF, 1, 10.0), self, view,
                        Factions.standard(), memory));
    }

    private static double stepsTo(Plan plan) {
        return WorldJson.MODEL.fromJson(plan.actionSpec().params(), Step.Params.class).to().x();
    }

    @ParameterizedTest
    @ValueSource(strings = {"wild-boar", "great-stag", "giant-beetle", "brown-bear"})
    void aHeroInSightWhoStaysPutIsLeftAlone(String prototype) {
        Meadow meadow = new Meadow(prototype, new Position(8.0, 3.0), new Position(2.0, 3.0));
        for (int i = 0; i < 100; i++) {
            meadow.waitFor(1);
            assertThat(meadow.memory().mind() == null || meadow.memory().mind().provoked() == null).isTrue();
        }
        assertThat(meadow.done()).contains("step", "wait").doesNotContain("strike", "yell");
        assertThat(meadow.hero().hp()).isEqualTo(1000.0);
    }

    @Test
    void oneComeTooNearIsFoughtByABoarAndFledByAStag() {
        Plan fight = options(Meadow.creature("wild-boar", Meadow.SELF, HERE), 2.4).getFirst();
        assertThat(stepsTo(fight)).isGreaterThan(HERE.x());
        assertThat(fight.mind().provoked()).isEqualTo(10.0);
        Plan flight = options(Meadow.creature("great-stag", Meadow.SELF, HERE), 4.9).getFirst();
        assertThat(stepsTo(flight)).isLessThan(HERE.x());
        assertThat(flight.mind().mode()).isEqualTo(Mind.Mode.FLEE);
        for (String prototype : List.of("wild-boar", "great-stag")) {
            assertThat(options(Meadow.creature(prototype, Meadow.SELF, HERE), 5.1))
                    .allSatisfy(plan -> assertThat(plan.mind().provoked()).isNull());
        }
    }

    @Test
    void oneThatStruckItIsAnsweredFromAnywhereInSight() {
        Entity boar = Meadow.creature("wild-boar", Meadow.SELF, HERE).withFoe(Meadow.HERO);
        assertThat(stepsTo(options(boar, 7.0).getFirst())).isGreaterThan(HERE.x());
        Entity stag = Meadow.creature("great-stag", Meadow.SELF, HERE).withFoe(Meadow.HERO);
        assertThat(stepsTo(options(stag, 7.0).getFirst())).isLessThan(HERE.x());
    }

    @Test
    void oneThatAnotherIntelligenceLeftFleeingIsItselfAgain() {
        Entity boar = Meadow.creature("wild-boar", Meadow.SELF, HERE);
        Mind fled = new Mind(Mind.Mode.FLEE, 1.0, null, null).stuckAt(5.0);
        AreaView view = AreaView.of(Meadow.AREA, new Area("room", 10.0), Map.of(Meadow.SELF, boar));
        assertThat(new Grazer().intelligence(new TestBehaviours().drawing(new SplittableRandom(1)))
                .options(new Situation(new TurnFrame(Meadow.AREA, Meadow.SELF, 1, 10.0), boar, view,
                        Factions.standard(), Memory.NONE.withMind(fled))))
                .allSatisfy(plan -> assertThat(plan.mind()).extracting(Mind::mode, Mind::stuck)
                        .containsExactly(Mind.Mode.HUNT, null));
    }

    @Test
    void aBoarFightsUntilItsFoeIsGoneAndThenCalmsDown() {
        Meadow meadow = new Meadow("wild-boar", new Position(8.0, 3.0), new Position(4.0, 3.0));
        meadow.goTo(new Position(6.5, 3.0));
        meadow.waitFor(8);
        assertThat(meadow.done()).contains("strike");
        assertThat(meadow.memory().mind().provoked()).isNotNull();
        meadow.put(new Position(19.0, 1.0));
        meadow.waitFor(10);
        assertThat(meadow.memory().mind().provoked()).as("not yet").isNotNull();
        meadow.waitFor(15);
        assertThat(meadow.memory().mind().provoked()).isNull();
        meadow.done();
        meadow.waitFor(20);
        assertThat(meadow.done()).as("it wanders again, or sleeps").doesNotContain("strike", "yell");
    }

    @Test
    void aStagGetsAwayStaysAwayAndCalmsDown() {
        Meadow meadow = new Meadow("great-stag", new Position(8.0, 6.0), new Position(1.5, 3.0));
        meadow.waitFor(5);
        assertThat(meadow.seen()).isTrue();
        assertThat(meadow.memory().mind().mode()).isEqualTo(Mind.Mode.HUNT);
        meadow.goTo(new Position(4.5, 4.5));
        meadow.waitFor(12);
        assertThat(meadow.seen()).as("it got out of sight").isFalse();
        assertThat(meadow.memory().mind().mode()).isEqualTo(Mind.Mode.FLEE);
        assertThat(meadow.done()).doesNotContain("strike");
        for (int i = 0; i < 30; i++) {
            meadow.waitFor(1);
            assertThat(meadow.seen()).as("it doesn't come back, second " + i).isFalse();
        }
        assertThat(meadow.memory().mind()).extracting(Mind::mode, Mind::provoked)
                .containsExactly(Mind.Mode.HUNT, null);
        assertThat(meadow.hero().hp()).isEqualTo(1000.0);
    }

    @Test
    void aBoarPeltedFromOutOfSightClosesInAndStrikes() {
        Meadow meadow = new Meadow("wild-boar", new Position(9.7, 10.0), new Position(1.0, 10.0));
        assertThat(meadow.seen()).isFalse();
        meadow.pelt();
        assertThat(meadow.memory().unseenAttack().direction()).isEqualTo(Compass.WEST);
        meadow.waitFor(12);
        assertThat(meadow.done()).contains("strike");
    }

    @Test
    void aStagPeltedFromOutOfSightRunsAwayAndThenRests() {
        Meadow meadow = new Meadow("great-stag", new Position(9.7, 10.0), new Position(1.0, 10.0));
        meadow.pelt();
        double before = meadow.apart();
        meadow.waitFor(3);
        assertThat(meadow.done()).containsOnly("step");
        assertThat(meadow.apart()).isGreaterThan(before + 3.0);
        assertThat(meadow.memory().mind().mode()).isEqualTo(Mind.Mode.FLEE);
        meadow.waitFor(30);
        meadow.done();
        assertThat(meadow.memory().mind()).extracting(Mind::mode, Mind::provoked)
                .containsExactly(Mind.Mode.HUNT, null);
    }

    @ParameterizedTest
    @ValueSource(doubles = {0.8, 6.0, 11.2})
    void aStagWithItsBackToAWallDoesNotGoToAndFro(double y) {
        Meadow meadow = new Meadow("great-stag", new Position(18.6, y), new Position(12.0, y));
        meadow.put(new Position(1.0, 10.0));
        meadow.attacked(Meadow.SELF, new UnseenAttack(Compass.WEST, 0.0));
        List<Position> places = new ArrayList<>(List.of(meadow.self().position()));
        for (int i = 0; i < 18; i++) {
            meadow.waitFor(1);
            Position now = meadow.self().position();
            if (now.distanceTo(places.getLast()) > 0.01) {
                assertThat(places).as("it was here before").noneMatch(place -> place.distanceTo(now) < 0.01);
                places.add(now);
            }
        }
        assertThat(places).hasSizeGreaterThan(1);
    }
}

