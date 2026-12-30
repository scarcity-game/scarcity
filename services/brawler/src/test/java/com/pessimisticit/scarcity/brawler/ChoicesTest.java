package com.pessimisticit.scarcity.brawler;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.data.Offset.offset;

import com.pessimisticit.scarcity.brawler.BrawlerProperties.ContemplateSettings;
import com.pessimisticit.scarcity.combat.Reach;
import com.pessimisticit.scarcity.combat.Strike;
import com.pessimisticit.scarcity.combat.Throw;
import com.pessimisticit.scarcity.controller.Choice;
import com.pessimisticit.scarcity.controller.CommonProperties;
import com.pessimisticit.scarcity.controller.TurnFrame;
import com.pessimisticit.scarcity.hunting.Alarm;
import com.pessimisticit.scarcity.hunting.Paths;
import com.pessimisticit.scarcity.hunting.Quarry;
import com.pessimisticit.scarcity.hunting.Roaming;
import com.pessimisticit.scarcity.hunting.Trail;
import com.pessimisticit.scarcity.world.model.Area;
import com.pessimisticit.scarcity.world.model.Compass;
import com.pessimisticit.scarcity.world.model.Controller;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Faction;
import com.pessimisticit.scarcity.world.model.Factions;
import com.pessimisticit.scarcity.world.model.Heard;
import com.pessimisticit.scarcity.world.model.LastSeen;
import com.pessimisticit.scarcity.world.model.Materials;
import com.pessimisticit.scarcity.world.model.Memory;
import com.pessimisticit.scarcity.world.model.Mind;
import com.pessimisticit.scarcity.world.model.Player;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.Prototypes;
import com.pessimisticit.scarcity.world.model.Shape;
import com.pessimisticit.scarcity.world.model.Stairs;
import com.pessimisticit.scarcity.world.model.rules.AreaView;
import com.pessimisticit.scarcity.world.model.rules.DrinkAction;
import com.pessimisticit.scarcity.world.model.rules.EquipAction;
import com.pessimisticit.scarcity.world.model.rules.FakeContext;
import com.pessimisticit.scarcity.world.model.rules.Noise;
import com.pessimisticit.scarcity.world.model.rules.ScriptedRandom;
import com.pessimisticit.scarcity.world.model.rules.Sight;
import com.pessimisticit.scarcity.world.model.rules.Step;
import com.pessimisticit.scarcity.world.model.rules.Traverse;
import com.pessimisticit.scarcity.world.model.rules.Wait;
import com.pessimisticit.scarcity.world.model.rules.Yell;
import io.micrometer.observation.ObservationRegistry;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.random.RandomGeneratorFactory;
import org.junit.jupiter.api.Test;

/**
 * One that carries nothing has exactly one choice on every turn: yell at a new foe, strike the quarry in reach, step
 * toward it out of reach, wait with nobody to fight. Whom it fights is the game's faction relations and its foes.
 */
class ChoicesTest {

    static final String AREA = "area:00000000-0000-4000-8000-000000000002";
    static final String SELF = "entity:00000000-0000-4000-8000-000000000021";
    static final String DOG = "entity:00000000-0000-4000-8000-000000000022";
    static final String KIN = "entity:00000000-0000-4000-8000-000000000023";
    static final String HERO = "entity:00000000-0000-4000-8000-000000000024";
    static final String FAR_DOG = "entity:00000000-0000-4000-8000-000000000025";
    private static final Controller BRAWLER = new Controller.Service("brawler");
    /** An arena's relations: goblins and beasts fight each other, nobody fights players. */
    static final Factions ARENA = new Factions(Map.of("goblin", new Faction(List.of("beast")),
            "beast", new Faction(List.of("goblin"))));

    /** Every way to fight is switched on. */
    static final CommonProperties ALL_ALLOWED = new CommonProperties("brawler", CommonProperties.Mode.ENDPOINT, 1L,
            Map.of("strike", 1.0, "throw", 1.0, "equip", 1.0, "drink", 1.0, "step", 1.0), null);

    private final Paths paths = new Paths(ObservationRegistry.NOOP, "brawler");
    private final Quarry quarry = new Quarry(paths);
    private final Fight fight = new Fight(quarry, 1.0, ALL_ALLOWED);
    // Seeded so a blocked roam (all TRIES) cannot flake the tests (#600).
    private final Roaming roaming =
            new Roaming(1.0, 60.0, 20.0, RandomGeneratorFactory.of("L64X128MixRandom").create(600L), paths);
    private final Trail trail = new Trail(quarry, paths, 1.0);
    private final Alarm alarm = new Alarm(quarry, 60.0, true);
    private final List<Choice> choices = List.of(new YellChoice(alarm),
            new CalmChoice(new FightChoice(Strike.NAME, fight), alarm),
            new CalmChoice(new FightChoice(Throw.NAME, fight), alarm),
            new CalmChoice(new FightChoice(EquipAction.NAME, fight), alarm),
            new CalmChoice(new FightChoice(DrinkAction.NAME, fight), alarm),
            new CalmChoice(new TraverseChoice(trail), alarm),
            new CalmChoice(new StepChoice(fight, quarry, trail, roaming), alarm),
            new CalmChoice(new WaitChoice(fight, trail, roaming, 1.0, new ContemplateSettings(0.0, 1.5)), alarm));

    /** A goblin of the prototype at {@code (x, y)}: radius 0.25, reach its radius. */
    static Entity goblin(String id, double x, double y) {
        return Prototypes.standard().get("goblin").withPosition(new Position(x, y)).withHp(8.0)
                .withActions(List.of("strike", "step", "wait")).withController(BRAWLER).withId(id).withVersion(1);
    }

    static Entity dog(String id, double x, double y) {
        return Prototypes.standard().get("wild-dog").withPosition(new Position(x, y)).withHp(6.0)
                .withActions(List.of("strike", "step", "wait")).withController(BRAWLER).withId(id).withVersion(1);
    }

    static Entity hero(double x, double y) {
        return new Player("goblin", "hero").withPosition(new Position(x, y)).withMass(70_000.0).withRadius(0.3)
                .withDamageable(true).withHp(10.0).withId(HERO).withVersion(1);
    }

    private static Choice.Situation situation(Entity self, Factions factions, Entity... others) {
        Map<String, Entity> entities = new LinkedHashMap<>();
        entities.put(self.id(), self);
        for (Entity e : others) {
            entities.put(e.id(), e);
        }
        AreaView view = AreaView.of(AREA, new Area(AREA, 0.0), entities);
        return new Choice.Situation(new TurnFrame(AREA, self.id(), 1, 0.0), self, view, factions);
    }

    private List<Choice.Plan> feasible(Choice.Situation situation) {
        return choices.stream().map(choice -> choice.plan(situation)).filter(Choice.Plan::feasible).toList();
    }

    private Choice.Plan only(Choice.Situation situation) {
        List<Choice.Plan> plans = feasible(situation);
        assertThat(plans).hasSize(1);
        return plans.getFirst();
    }

    @Test
    void aQuarryInReachIsStruck() {
        // gap: 0.6 - 0.25 - 0.22 = 0.13, within the goblin's reach (its radius, 0.25)
        Choice.Plan plan = only(situation(goblin(SELF, 0.0, 0.0), ARENA, dog(DOG, 0.6, 0.0)));
        assertThat(plan.actionSpec()).isEqualTo(Strike.specFor(DOG));
    }

    @Test
    void aQuarryOutOfReachIsChasedAtMostTheMaxDistance() {
        Entity self = goblin(SELF, 0.0, 0.0);
        Choice.Plan plan = only(situation(self, ARENA, dog(DOG, 4.0, 0.0)));
        assertThat(plan.actionSpec().type()).isEqualTo(Step.INSTANCE.name());
        Position to = new Position(plan.actionSpec().params().path("to").path("x").asDouble(),
                plan.actionSpec().params().path("to").path("y").asDouble());
        assertThat(to.x()).isCloseTo(Math.min(1.0, self.stepLimit()), offset(1e-9));
        assertThat(to.y()).isCloseTo(0.0, offset(1e-9));
    }

    @Test
    void theLastStepStopsInReach() {
        Entity self = goblin(SELF, 0.0, 0.0);
        Entity dog = dog(DOG, 1.2, 0.0);
        Position to = stepTo(only(situation(self, ARENA, dog)));
        Entity there = self.withPosition(to);
        assertThat(new Reach(there, dog).inReach(situation(there, ARENA, dog).areaView())).isTrue();
        assertThat(new Reach(there, dog).gap()).isPositive();
    }

    @Test
    void aQuarryInReachBehindAWallIsReachedRoundItAndThenStruck() {
        // A wall 0.05 m thick between them, from y = -1 to y = 1; the gap across it is 0.13, within reach.
        Entity wall = Materials.standard().get("granite").wall(List.of(new Position(0.27, -1.0),
                new Position(0.32, -1.0),
                new Position(0.32, 1.0), new Position(0.27, 1.0))).withId(FAR_DOG).withVersion(1);
        Entity dog = dog(DOG, 0.6, 0.0);
        Entity self = goblin(SELF, 0.0, 0.0);
        Choice.Plan plan = only(situation(self, ARENA, dog, wall));
        assertThat(plan.actionSpec().type()).isEqualTo("step");
        int steps = 0;
        while (plan.actionSpec().type().equals("step") && steps < 20) {
            self = self.withPosition(stepTo(plan));
            plan = only(situation(self, ARENA, dog, wall));
            steps++;
        }
        assertThat(plan.actionSpec()).isEqualTo(Strike.specFor(DOG));
        assertThat(self.position().x()).as("past the wall's far end or side").isGreaterThan(0.0);
    }

    @Test
    void itGoesForTheNearestOfThoseItIsHostileTo() {
        Choice.Plan plan = only(situation(goblin(SELF, 0.0, 0.0), ARENA, dog(FAR_DOG, 0.0, 3.0),
                dog(DOG, 0.6, 0.0)));
        assertThat(plan.actionSpec()).isEqualTo(Strike.specFor(DOG));
    }

    @Test
    void kinOfTheSameFactionAreNeverTargets() {
        Choice.Plan plan = only(situation(goblin(SELF, 0.0, 0.0), ARENA, goblin(KIN, 0.6, 0.0)));
        assertThat(plan.actionSpec().type()).isEqualTo("step");
    }

    @Test
    void aSideTheFactionIsNotHostileToIsLeftAlone() {
        // The arena leaves players alone; the standard relations make goblins attack them on sight.
        assertThat(only(situation(goblin(SELF, 0.0, 0.0), ARENA, hero(0.6, 0.0))).actionSpec().type())
                .isEqualTo("step");
        assertThat(only(situation(goblin(SELF, 0.0, 0.0), Factions.standard(), hero(0.6, 0.0))).actionSpec())
                .isEqualTo(Strike.specFor(HERO));
        assertThat(only(situation(goblin(SELF, 0.0, 0.0), Factions.standard(), dog(DOG, 0.6, 0.0)))
                .actionSpec().type()).isEqualTo("step");
    }

    @Test
    void aNeutralStrikesBackAtAFoe() {
        Entity self = goblin(SELF, 0.0, 0.0);
        Factions none = new Factions(Map.of());
        assertThat(only(situation(self, none, goblin(KIN, 0.6, 0.0))).actionSpec().type()).isEqualTo("step");
        assertThat(only(situation(self.withFoe(KIN), none, goblin(KIN, 0.6, 0.0))).actionSpec())
                .isEqualTo(Strike.specFor(KIN));
    }

    /** Stairs at (3, 0) that {@code side} took at 0; the turns here are at 0. */
    private static Entity stairsTakenBy(String side) {
        return Stairs.down("stairs").withTo(FAR_DOG, "area:00000000-0000-4000-8000-000000000009")
                .withTaken(new Stairs.Taken(HERO, side, 0.0)).withPosition(new Position(3.0, 0.0))
                .withId(KIN).withVersion(1);
    }

    private static Entity follower(double x) {
        return goblin(SELF, x, 0.0).withActions(List.of("strike", "step", "wait", "traverse"));
    }

    @Test
    void itGoesToTheStairsItsQuarryLeftByAndTakesThem() {
        Entity stairs = stairsTakenBy("player");
        Position to = stepTo(only(situation(follower(0.0), Factions.standard(), stairs)));
        assertThat(to.x()).as("toward the stairs").isGreaterThan(0.0);
        assertThat(to.y()).isCloseTo(0.0, offset(1e-9));
        assertThat(only(situation(follower(2.5), Factions.standard(), stairs)).actionSpec())
                .isEqualTo(new Traverse.Params(KIN).spec());
    }

    @Test
    void itFollowsNobodyItIsNotHostileToAndFightsWhoIsHereFirst() {
        assertThat(only(situation(follower(2.5), Factions.standard(), stairsTakenBy("goblin"))).actionSpec().type())
                .isEqualTo("step");
        assertThat(only(situation(follower(2.5), ARENA, stairsTakenBy("beast"), dog(DOG, 3.1, 0.0))).actionSpec())
                .isEqualTo(Strike.specFor(DOG));
    }

    @Test
    void oneTooBigForTheAreaChasesThroughAGapAsWideAsItsPassage() {
        // Walls on x = 2 with a gap of 0.8 m between them: a giant of radius 0.85 fits none, one held to 0.3 does.
        Entity giant = Prototypes.standard().get("hill-giant").withPosition(new Position(0.0, 0.0)).withId(SELF)
                .withVersion(1);
        Map<String, Entity> entities = new LinkedHashMap<>();
        entities.put(SELF, giant);
        entities.put(HERO, hero(5.0, 0.0));
        entities.put(KIN, granite(KIN, -9.0, -0.4));
        entities.put(DOG, granite(DOG, 0.4, 9.0));
        Area area = new Area(AREA, 0.0);
        assertThat(quarry.route(new Choice.Situation(new TurnFrame(AREA, SELF, 1, 0.0), giant,
                AreaView.of(AREA, area.withPassage(0.3), entities), Factions.standard())).orElseThrow())
                .as("straight through").hasSize(1);
        assertThat(quarry.route(new Choice.Situation(new TurnFrame(AREA, SELF, 1, 0.0), giant,
                AreaView.of(AREA, area, entities), Factions.standard())).orElseThrow())
                .as("round the end of the walls").hasSizeGreaterThan(1);
    }

    /** A wall from x = 2 to 2.2. */
    private static Entity granite(String id, double minY, double maxY) {
        return Materials.standard().get("granite").wall(List.of(new Position(2.0, minY), new Position(2.2, minY),
                new Position(2.2, maxY), new Position(2.0, maxY))).withId(id).withVersion(1);
    }

    @Test
    void withNobodyInRangeItRoams() {
        Entity self = goblin(SELF, 0.0, 0.0);
        Choice.Plan plan = only(situation(self, ARENA));
        double limit = Math.min(1.0, self.stepLimit());
        assertThat(stepTo(plan).distanceTo(self.position())).isBetween(limit / 2 - 1e-9, limit + 1e-9);
    }

    /** A goblin at the origin, its turn since 100, that last saw a dog at {@code place} at {@code time}. */
    private static Choice.Situation remembering(Position place, double time, Entity... others) {
        Choice.Situation now = situation(goblin(SELF, 0.0, 0.0), ARENA, others);
        return new Choice.Situation(new TurnFrame(AREA, SELF, 1, 100.0), now.entity(), now.areaView(), ARENA,
                new Memory(List.of(new LastSeen(DOG, place, time)), null));
    }

    @Test
    void withNobodyInSightItGoesToWhereItLastSawAFoe() {
        Position to = stepTo(only(remembering(new Position(0.0, 5.0), 40.0)));
        assertThat(to.x()).isCloseTo(0.0, offset(1e-9));
        assertThat(to.y()).isCloseTo(1.0, offset(1e-9));
    }

    @Test
    void aFoeInSightComesBeforeOneRemembered() {
        Position to = stepTo(only(remembering(new Position(0.0, 5.0), 99.0, dog(FAR_DOG, 4.0, 0.0))));
        assertThat(to.x()).isCloseTo(1.0, offset(1e-9));
    }

    @Test
    void aFoeSeenTooLongAgoIsNotLookedFor() {
        // It roams as if it remembered nobody: the same seed, the same draws.
        Position old = stepTo(only(remembering(new Position(0.0, 5.0), 39.0)));
        Roaming fresh = new Roaming(1.0, 60.0, 20.0, RandomGeneratorFactory.of("L64X128MixRandom").create(600L), paths);
        Choice.Plan roam = fresh.plan(situation(goblin(SELF, 0.0, 0.0), ARENA));
        assertThat(old).isEqualTo(stepTo(roam));
    }

    /** {@code self}'s turn at {@code time}, with {@code memory}, under the standard relations. */
    static Choice.Situation turn(Entity self, double time, Memory memory, Entity... others) {
        return new Choice.Situation(new TurnFrame(AREA, SELF, 1, time), self,
                situation(self, Factions.standard(), others).areaView(), Factions.standard(), memory);
    }

    /** What a goblin at the origin remembers after somebody struck a blow at {@code place}, at 10. */
    private static Memory afterABlowAt(Position place) {
        Entity hero = hero(place.x(), place.y());
        FakeContext ctx = new FakeContext(new Area(AREA, 10.0), Map.of(SELF, goblin(SELF, 0.0, 0.0), HERO, hero),
                new ScriptedRandom());
        Noise.INSTANCE.run(new Noise.Params(Noise.Kind.FIGHT, 50.0, place, null, HERO), ctx);
        return ctx.heard.containsKey(SELF) ? Memory.NONE.hearing(ctx.heard.get(SELF)) : Memory.NONE;
    }

    @Test
    void oneOutOfSightOfAFightComesToLook() {
        Entity wall = Materials.standard().get("granite").wall(List.of(new Position(2.0, -9.0), new Position(2.2, -9.0),
                new Position(2.2, 2.0), new Position(2.0, 2.0))).withId(KIN).withVersion(1);
        Entity fighter = hero(5.0, 0.0);
        Entity self = goblin(SELF, 0.0, 0.0);
        Memory memory = afterABlowAt(fighter.position());
        for (double time = 10.0; time < 30.0; time += 1.0) {
            Sight sight = new Sight(self, 8.0, List.of((Shape.Polygon) wall.shape()));
            if (sight.perceives(fighter)) {
                assertThat(time).as("not from where it was").isGreaterThan(10.0);
                return;
            }
            memory = sight.remembered(memory, List.of(), time);
            self = self.withPosition(stepTo(only(turn(self, time, memory, wall))));
        }
        throw new AssertionError("it never saw the fight");
    }

    @Test
    void oneOutOfEarshotOfAFightRoamsOn() {
        Memory memory = afterABlowAt(new Position(12.0, 0.0));
        assertThat(memory).isEqualTo(Memory.NONE);
        Roaming fresh = new Roaming(1.0, 60.0, 20.0, RandomGeneratorFactory.of("L64X128MixRandom").create(600L), paths);
        Choice.Situation turn = turn(goblin(SELF, 0.0, 0.0), 10.0, memory);
        assertThat(stepTo(only(turn))).isEqualTo(stepTo(fresh.plan(turn)));
    }

    static Entity voiced() {
        return goblin(SELF, 0.0, 0.0).withActions(List.of("strike", "step", "wait", "yell"));
    }

    @Test
    void itYellsOncePerEncounterAndThenFights() {
        Entity beside = hero(0.6, 0.0);
        Choice.Plan first = only(turn(voiced(), 5.0, Memory.NONE, beside));
        assertThat(first.actionSpec()).isEqualTo(Yell.specFor());
        Choice.Plan second = only(turn(voiced(), 5.1, Memory.NONE.withMind(first.mind()), beside));
        assertThat(second.actionSpec()).isEqualTo(Strike.specFor(HERO));
        assertThat(second.mind()).isEqualTo(new Mind(Mind.Mode.HUNT, 5.0, null, null).alarmedAt(5.1));

        // Chasing one, and with no way to one, it keeps in mind that it saw somebody.
        Memory memory = Memory.NONE.withMind(second.mind());
        assertThat(only(turn(voiced(), 6.0, memory, hero(4.0, 0.0))).mind().alarmed()).isEqualTo(6.0);
        assertThat(only(turn(voiced().withSpeed(null), 6.0, memory, hero(4.0, 0.0))).mind().alarmed()).isEqualTo(6.0);
        // Nobody in sight: it stays as it was, and so does its quiet.
        assertThat(only(turn(voiced(), 30.0, memory)).mind()).isEqualTo(second.mind());
        assertThat(only(turn(voiced(), 65.0, memory, beside)).actionSpec().type()).isEqualTo("strike");
        assertThat(only(turn(voiced(), 65.2, memory, beside)).actionSpec().type()).isEqualTo("yell");
    }

    @Test
    void itDoesNotYellBecauseItHeardAYell() {
        Memory memory = Memory.NONE.hearing(new Heard(Noise.Kind.YELL, 40.0, Compass.NORTH, 9.0));
        Choice.Plan look = only(turn(voiced(), 10.0, memory));
        assertThat(stepTo(look).y()).as("it goes and looks").isCloseTo(1.0, offset(1e-9));
        assertThat(look.mind().left()).as("not to go straight back").isEqualTo(new Position(0.0, 0.0));
    }

    @Test
    void oneWithNoVoiceFightsAtOnce() {
        assertThat(only(turn(goblin(SELF, 0.0, 0.0), 5.0, Memory.NONE, hero(0.6, 0.0))).actionSpec())
                .isEqualTo(Strike.specFor(HERO));
    }

    @Test
    void withNobodyInRangeAndNoSpeedItWaits() {
        Entity still = goblin(SELF, 0.0, 0.0).withSpeed(null);
        assertThat(only(situation(still, ARENA)).actionSpec().type()).isEqualTo("wait");
    }

    @Test
    void itContemplatesOnAShareOfItsTurnsInAFightAndRoaming() {
        Choice pausing = new WaitChoice(fight, trail, roaming, 1.0, new ContemplateSettings(0.03, 1.5));
        for (Choice.Situation turn : List.of(situation(goblin(SELF, 0.0, 0.0), ARENA, dog(DOG, 0.6, 0.0)),
                situation(goblin(SELF, 0.0, 0.0), ARENA, dog(DOG, 4.0, 0.0)),
                situation(goblin(SELF, 0.0, 0.0), ARENA))) {
            Choice.Plan pause = pausing.plan(turn);
            assertThat(pause.actionSpec()).isEqualTo(Wait.INSTANCE.spec(new Wait.Params(1.5)));
            assertThat(pause.worth() / (pause.worth() + only(turn).worth())).isCloseTo(0.03, offset(1e-9));
        }
        Entity still = goblin(SELF, 0.0, 0.0).withSpeed(null);
        assertThat(pausing.plan(situation(still, ARENA)).actionSpec()).as("with nothing to do it waits as before")
                .isEqualTo(Wait.INSTANCE.spec(new Wait.Params(1.0)));
    }

    @Test
    void fightersFromDensFurtherApartThanTheRangeMeetAndFight() {
        // 15 m apart, past the 8 m range: neither sees the other until roaming brings them near,
        // in a ring of walls 10 m in radius (the arena's are 20 m).
        Map<String, Entity> fighters = new LinkedHashMap<>();
        fighters.put(SELF, goblin(SELF, -7.5, 0.0));
        fighters.put(DOG, dog(DOG, 7.5, 0.0));
        boolean fought = false;
        for (int turn = 0; turn < 3000 && !fought; turn++) {
            for (String id : List.copyOf(fighters.keySet())) {
                Entity self = fighters.get(id);
                Map<String, Entity> inRange = new LinkedHashMap<>(fighters);
                inRange.values().removeIf(entity -> entity.position().distanceTo(self.position()) > 8.0);
                AreaView view = AreaView.of(AREA, new Area(AREA, 0.0), inRange);
                Choice.Situation situation = new Choice.Situation(new TurnFrame(AREA, id, 1, 0.0), self, view, ARENA);
                Choice.Plan plan = only(situation);
                if (plan.actionSpec().type().equals("strike")) {
                    fought = true;
                } else if (plan.actionSpec().type().equals("step")) {
                    Position to = stepTo(plan);
                    // Walls: a ring of radius 10 m that nobody leaves.
                    if (Math.hypot(to.x(), to.y()) <= 10.0) {
                        fighters.put(id, self.withPosition(to));
                    }
                }
            }
        }
        assertThat(fought).as("they met and one struck the other").isTrue();
    }

    @Test
    void whatCannotBeStruckIsNoQuarry() {
        Entity pillar = Prototypes.standard().get("pillar").withPosition(new Position(0.8, 0.0))
                .withFaction("beast").withId(DOG).withVersion(1);
        assertThat(only(situation(goblin(SELF, 0.0, 0.0), ARENA, pillar)).actionSpec().type()).isEqualTo("step");
    }

    private static Position stepTo(Choice.Plan plan) {
        assertThat(plan.actionSpec().type()).isEqualTo(Step.INSTANCE.name());
        return new Position(plan.actionSpec().params().path("to").path("x").asDouble(),
                plan.actionSpec().params().path("to").path("y").asDouble());
    }
}
