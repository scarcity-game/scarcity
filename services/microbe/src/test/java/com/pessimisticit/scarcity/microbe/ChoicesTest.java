package com.pessimisticit.scarcity.microbe;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.data.Offset.offset;

import com.pessimisticit.scarcity.behaviour.Intelligence;
import com.pessimisticit.scarcity.behaviour.TestBehaviours;
import com.pessimisticit.scarcity.combat.Arms;
import com.pessimisticit.scarcity.combat.Strike;
import com.pessimisticit.scarcity.controller.Choice.Plan;
import com.pessimisticit.scarcity.controller.Choice.Situation;
import com.pessimisticit.scarcity.controller.TurnFrame;
import com.pessimisticit.scarcity.world.model.Area;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Materials;
import com.pessimisticit.scarcity.world.model.Player;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.Prototypes;
import com.pessimisticit.scarcity.world.model.WorldJson;
import com.pessimisticit.scarcity.world.model.rules.AreaView;
import com.pessimisticit.scarcity.world.model.rules.Step;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** What microbe's creatures may do in a turn, under the standard faction relations. */
class ChoicesTest {

    private static final String AREA = "area:00000000-0000-4000-8000-000000000002";
    private static final String SELF = "entity:00000000-0000-4000-8000-0000000000e1";
    private static final String HERO = "entity:00000000-0000-4000-8000-0000000000e2";
    private static final String KIN = "entity:00000000-0000-4000-8000-0000000000e3";
    private static final String WALL = "entity:00000000-0000-4000-8000-0000000000c1";
    private final Intelligence microbe;

    ChoicesTest() {
        this.microbe = microbe(1);
    }

    private static Intelligence microbe(long seed) {
        return new Microbe().intelligence(new TestBehaviours().drawing(new SplittableRandom(seed)));
    }

    /** The creature as microbe gets it: read from world's JSON. */
    private static Entity creature(String prototype, String id, double x, double y) {
        Entity made = Prototypes.standard().get(prototype).withPosition(new Position(x, y)).withId(id).withVersion(1);
        return WorldJson.MODEL.fromJson(WorldJson.MODEL.toJson(made), Entity.class);
    }

    private static Entity hero(double x, double y) {
        return new Player("human", "hero").withPosition(new Position(x, y)).withMass(70_000.0).withRadius(0.3)
                .withDamageable(true).withHp(10.0).withId(HERO).withVersion(1);
    }

    private static Entity wall(String id, double x0, double y0, double x1, double y1) {
        return Materials.standard().get("granite").wall(List.of(new Position(x0, y0), new Position(x1, y0),
                new Position(x1, y1), new Position(x0, y1))).withId(id);
    }

    private static String side(int number) {
        return "entity:00000000-0000-4000-8000-0000000000d" + number;
    }

    private static Situation situation(Entity self, Map<String, Entity> others) {
        Map<String, Entity> all = new HashMap<>(others);
        all.put(SELF, self);
        AreaView view = AreaView.of(AREA, new Area("room", 0.0), all);
        return new Situation(new TurnFrame(AREA, SELF, 1, 0.0), self, view);
    }

    /** What {@code intelligence} may do, by action name. */
    private static Map<String, Plan> options(Intelligence intelligence, Situation situation) {
        return intelligence.options(situation).stream()
                .collect(Collectors.toMap(plan -> plan.actionSpec().type(), plan -> plan));
    }

    /** The step one seeded with {@code seed} may take; null: none. */
    private static Plan step(long seed, Situation situation) {
        return options(microbe(seed), situation).get("step");
    }

    private static Position to(Plan plan) {
        return WorldJson.MODEL.fromJson(plan.actionSpec().params(), Step.Params.class).to();
    }

    /** How far {@code prototype}, starting at the origin, is from a hero 5 m away after 40 steps. */
    private static double distanceAfterSteps(String prototype, long seed) {
        Intelligence microbe = microbe(seed);
        Entity hero = hero(5.0, 0.0);
        Entity self = creature(prototype, SELF, 0.0, 0.0);
        for (int i = 0; i < 40; i++) {
            Plan plan = options(microbe, situation(self, Map.of(HERO, hero))).get("step");
            if (plan == null) {
                break;
            }
            self = self.withPosition(to(plan));
        }
        return self.position().distanceTo(hero.position());
    }

    @ParameterizedTest
    @ValueSource(strings = {"green-slime", "zombie", "toadstool", "giant-centipede", "fire-ant", "giant-wasp"})
    void preyInReachIsStruckAndNothingElseIsFeasible(String prototype) {
        Entity self = creature(prototype, SELF, 0.0, 0.0);
        double near = self.radius() + 0.3 + new Arms(self).reach() / 2;
        Situation situation = situation(self, Map.of(HERO, hero(near, 0.0)));
        assertThat(microbe.options(situation)).extracting(Plan::actionSpec).containsExactly(Strike.specFor(HERO));
    }

    @ParameterizedTest
    @ValueSource(strings = {"green-slime", "zombie", "toadstool", "fire-ant"})
    void preyInReachBehindAWallIsNotStruckAndItWanders(String prototype) {
        Entity self = creature(prototype, SELF, 0.0, 0.0);
        double edge = self.radius() + 0.01;
        double near = self.radius() + 0.3 + new Arms(self).reach() / 4;
        Situation situation = situation(self, Map.of(HERO, hero(near, 0.0),
                WALL, wall(WALL, edge, -2.0, edge + 0.01, 2.0)));
        for (long seed = 0; seed < 20; seed++) {
            assertThat(to(step(seed, situation)).distanceTo(self.position())).as("seed " + seed)
                    .isGreaterThan(0.1);
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"green-slime", "zombie", "toadstool"})
    void oneThatDriftsReachesItsPreyAndStopsInReach(String prototype) {
        for (long seed = 0; seed < 20; seed++) {
            Entity self = creature(prototype, SELF, 0.0, 0.0);
            double reached = self.radius() + 0.3 + new Arms(self).reach();
            assertThat(distanceAfterSteps(prototype, seed)).as("seed " + seed).isLessThanOrEqualTo(reached);
        }
    }

    @Test
    void anInsectWandersWhoeverIsNear() {
        Plan alone = step(3, situation(creature("fire-ant", SELF, 0.0, 0.0), Map.of()));
        Plan sensing = step(3, situation(creature("fire-ant", SELF, 0.0, 0.0), Map.of(HERO, hero(4.0, 0.0))));
        assertThat(sensing).isEqualTo(alone);
    }

    @Test
    void preyBeyondItsVisionIsNotSensed() {
        // a slime sees 6 m
        Plan alone = step(3, situation(creature("green-slime", SELF, 0.0, 0.0), Map.of()));
        Plan far = step(3, situation(creature("green-slime", SELF, 0.0, 0.0), Map.of(HERO, hero(6.5, 0.0))));
        assertThat(far).isEqualTo(alone);
    }

    @Test
    void itsOwnKindIsNoPrey() {
        Situation situation = situation(creature("green-slime", SELF, 0.0, 0.0),
                Map.of(KIN, creature("grey-ooze", KIN, 0.8, 0.0)));
        assertThat(options(microbe, situation)).containsOnlyKeys("step", "wait");
    }

    @Test
    void preyBehindAWallLeavesItAClearStepToWander() {
        Situation situation = situation(creature("zombie", SELF, 0.0, 0.0),
                Map.of(HERO, hero(3.0, 0.0), WALL, wall(WALL, 0.3, -20.0, 0.8, 20.0)));
        for (long seed = 0; seed < 50; seed++) {
            Plan plan = step(seed, situation);
            assertThat(plan).as("seed " + seed).isNotNull();
            assertThat(situation.clearStep(to(plan))).isTrue();
        }
    }

    @Test
    void aSlowCreaturesStepIsWithinItsReach() {
        Entity toadstool = creature("toadstool", SELF, 0.0, 0.0);
        assertThat(toadstool.stepLimit()).isLessThan(1.0);
        Position to = to(step(1, situation(toadstool, Map.of())));
        assertThat(to.distanceTo(toadstool.position())).isCloseTo(toadstool.stepLimit(), offset(1e-9));
    }

    @Test
    void aMouseNeverStrikes() {
        Entity mouse = creature("mouse", SELF, 0.0, 0.0).withFoe(HERO);
        Situation situation = situation(mouse, Map.of(HERO, hero(0.36, 0.0)));
        assertThat(options(microbe, situation)).containsOnlyKeys("step", "wait");
    }

    @Test
    void inAWalledRoomAlmostEveryTurnHasAClearStepAndEachOneIsClear() {
        SplittableRandom where = new SplittableRandom(2);
        Map<String, Entity> walls = new HashMap<>();
        for (Entity side : List.of(wall(side(1), -0.5, -0.5, 10.5, 0.0), wall(side(2), 10.0, -0.5, 10.5, 8.5),
                wall(side(3), -0.5, 8.0, 10.5, 8.5), wall(side(4), -0.5, -0.5, 0.0, 8.5))) {
            walls.put(side.id(), side);
        }
        int feasible = 0;
        int iterations = 2000;
        for (int i = 0; i < iterations; i++) {
            // Anywhere the mouse (radius 0.2) fits, against the walls included.
            Entity mouse = WorldJson.MODEL.fromJson(Fixtures.mouse(where.nextDouble(0.2, 9.8),
                    where.nextDouble(0.2, 7.8)),
                    Entity.class).withId(SELF);
            Situation situation = situation(mouse, walls);
            Plan plan = options(microbe, situation).get("step");
            if (plan != null) {
                feasible++;
                assertThat(situation.clearStep(to(plan))).isTrue();
            }
        }
        assertThat(feasible / (double) iterations).as("turns with a clear step").isGreaterThan(0.99);
    }
}
