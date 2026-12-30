package com.pessimisticit.scarcity.world.engine;

import static com.pessimisticit.scarcity.world.engine.Room.HERMIT;
import static com.pessimisticit.scarcity.world.engine.Room.RAT;
import static org.assertj.core.api.Assertions.assertThat;

import com.pessimisticit.scarcity.combat.Strike;
import com.pessimisticit.scarcity.world.model.ActionSpec;
import com.pessimisticit.scarcity.world.model.Attributes;
import com.pessimisticit.scarcity.world.model.Controller;
import com.pessimisticit.scarcity.world.model.Creature;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.Prototypes;
import com.pessimisticit.scarcity.world.model.Stairs;
import com.pessimisticit.scarcity.world.model.Turn;
import com.pessimisticit.scarcity.world.model.WorldJson;
import com.pessimisticit.scarcity.world.model.rules.AreaView;
import com.pessimisticit.scarcity.world.model.rules.Arrive;
import com.pessimisticit.scarcity.world.model.rules.Sleep;
import com.pessimisticit.scarcity.world.model.rules.Traverse;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import org.junit.jupiter.api.Test;

/** Mobs that sleep (docs/actions.md, "Dormant mobs"). The hermit, an npc, keeps the area running. */
class DormancyTest {

    private static final String GOBLIN = "entity:00000000-0000-4000-8000-0000000000b5";
    private static final String PLACEHOLDER = "entity:00000000-0000-4000-8000-0000000000b1";
    private static final String STAIRS = "entity:00000000-0000-4000-8000-0000000000a1";
    private static final Controller BRAWLER = new Controller.Service("brawler");

    /** Decides brawler's turns with {@code choice}, and keeps them. */
    private record Asked(Function<Turn, ActionSpec> choice, List<Turn> turns) implements Decider {

        Asked(Function<Turn, ActionSpec> choice) {
            this(choice, new ArrayList<>());
        }

        @Override
        public boolean decides(Controller controller) {
            return BRAWLER.equals(controller);
        }

        @Override
        public Optional<Decision> decide(AreaView areaView, Turn turn) {
            turns.add(turn);
            return Optional.of(new Decision(choice.apply(turn), null));
        }

        List<Double> of(String mob) {
            return turns.stream().filter(turn -> turn.entity().equals(mob)).map(Turn::since).toList();
        }
    }

    private static Entity rat() {
        return Room.rat(null).withController(BRAWLER).withActions(List.of("step", "wait", "sleep", "traverse"));
    }

    private static Store room() {
        return new Store(Room.area(10.0)).put(HERMIT, Room.hermit());
    }

    @Test
    void aSleeperIsAskedOnceAndHoldsNothingUp() {
        Store store = room().put(RAT, rat());
        Asked asked = new Asked(_ -> Sleep.specFor());
        store.advance(Room.intent(Room.waitFor(5.0)), new ScriptedRandom(), asked);
        assertThat(store.state(RAT).dormant()).isTrue();
        long version = store.version(RAT);

        for (int i = 0; i < 3; i++) {
            AdvanceResult result = store.advance(Room.intent(Room.waitFor(100.0)), new ScriptedRandom(), asked);
            assertThat(result.write(RAT)).isEmpty();
            assertThat(result.area().queue()).extracting(Turn::entity).containsExactly(HERMIT);
        }

        assertThat(store.area().time()).isEqualTo(315.0);
        assertThat(asked.of(RAT)).containsExactly(10.0);
        assertThat(store.version(RAT)).isEqualTo(version);
        Entity read = WorldJson.MODEL.fromJson(WorldJson.MODEL.toJson(store.state(RAT)), Entity.class);
        assertThat(read.dormant()).as("as stored").isTrue();
    }

    @Test
    void aBlowWakesItInTheMiddleOfAnAdvance() {
        Entity goblin = ((Creature) Prototypes.standard().get("goblin")).withSkills(Map.of())
                .withAttributes(new Attributes(1.0, 1.0, 1.0, 1.0)).withController(BRAWLER)
                .withPosition(new Position(2.0, 2.0)).withActions(List.of("strike", "wait"));
        Entity sleeper = Prototypes.standard().get("goblin").withController(BRAWLER).withHp(100.0).withMaxHp(100.0)
                .withPosition(new Position(2.6, 2.0)).withActions(List.of("wait", "sleep"));
        Store store = room().put(RAT, sleeper).put(GOBLIN, goblin);
        // The sleeper is up first; the goblin waits 3 s, then strikes and misses.
        Asked asked = new Asked(turn -> {
            if (turn.entity().equals(GOBLIN)) {
                return turn.since() == 13.0 ? Strike.specFor(RAT) : Room.waitFor(3.0);
            }
            return turn.since() == 10.0 ? Sleep.specFor() : Room.waitFor(50.0);
        });
        store.advance(Room.intent(Room.waitFor(20.0)), new ScriptedRandom().normal(-3.0), asked);

        double struck = asked.of(RAT).get(1);
        assertThat(asked.of(RAT)).hasSize(2);
        assertThat(struck).as("as the blow lands, not when the advance ends").isBetween(13.0, 16.0);
        assertThat(store.state(RAT).actionInProgress().start()).isEqualTo(struck);
    }

    @Test
    void aNoiseWakesOneInEarshotAsItSoundsAndNoOther() {
        // The hermit's step sounds 2 m from the rat, and 8 m from the goblin.
        Store store = room().put(RAT, rat().withPosition(new Position(8.0, 2.0)))
                .put(GOBLIN, rat().withPosition(new Position(1.0, 1.0)));
        Asked asked = new Asked(turn -> turn.since() == 10.0 ? Sleep.specFor() : Room.waitFor(1.0));
        store.advance(Room.intent(Room.waitFor(5.0)), new ScriptedRandom(), asked);

        AdvanceResult result = store.advance(Room.intent(Room.stepTo(8.0, 5.0)), new ScriptedRandom(), asked);

        assertThat(result.area().time()).isEqualTo(17.0);
        assertThat(asked.of(RAT))
                .as("up from the moment of the noise, in the same advance")
                .containsExactly(10.0, 15.0, 16.0);
        assertThat(asked.of(GOBLIN)).containsExactly(10.0);
        assertThat(store.state(GOBLIN).dormant()).isTrue();
    }

    @Test
    void aNoiseWakesOneThoughNoDeciderListens() {
        Store store = room().put(RAT, rat().withPosition(new Position(8.0, 2.0)));
        store.advance(Room.intent(Room.waitFor(5.0)), new ScriptedRandom(), new Asked(_ -> Sleep.specFor()));

        AdvanceResult result = store.advance(Room.intent(Room.stepTo(8.0, 5.0)), new ScriptedRandom());

        assertThat(result.area().activeEntity()).isEqualTo(new Turn(RAT, BRAWLER, 15.0));
        assertThat(result.log()).filteredOn(entry -> entry.kind() == LogEntry.Kind.ACTION_INTERRUPTED).singleElement()
                .satisfies(entry -> assertThat(entry.resource()).isEqualTo(RAT));
    }

    @Test
    void aSleeperKilledInItsSleepIsGoneAndTheAreaRunsOn() {
        Entity goblin = ((Creature) Prototypes.standard().get("goblin")).withSkills(Map.of())
                .withAttributes(new Attributes(1.0, 1.0, 1.0, 1.0)).withController(BRAWLER)
                .withPosition(new Position(2.0, 2.0)).withActions(List.of("strike", "wait"));
        Entity sleeper = ((Creature) Prototypes.standard().get("goblin").withController(BRAWLER).withHp(0.01)
                .withPosition(new Position(2.6, 2.0)).withActions(List.of("sleep"))).withBloodColor(null);
        Store store = room().put(RAT, sleeper).put(GOBLIN, goblin);
        Asked asked = new Asked(turn -> {
            if (turn.entity().equals(RAT)) {
                return Sleep.specFor();
            }
            return turn.since() == 10.0 ? Strike.specFor(RAT) : Room.waitFor(3.0);
        });
        AdvanceResult result = store.advance(Room.intent(Room.waitFor(20.0)),
                new ScriptedRandom().uniform(0.9).normal(3.0, 0.0, 0.0), asked);

        assertThat(store.has(RAT)).isFalse();
        assertThat(asked.of(RAT)).containsExactly(10.0);
        assertThat(result.area().time()).isEqualTo(30.0);
    }

    @Test
    void aWarmUpInWhichEveryoneSleepsEndsAtTheArrival() {
        Entity placeholder = new Arrive.Params(100.0)
                .placeholder(Room.hermit().withId(HERMIT), List.of(), new Position(5.0, 4.0));
        Store store = new Store(Room.area(0.0)).put(PLACEHOLDER, placeholder).put(RAT, rat());
        Asked asked = new Asked(_ -> Sleep.specFor());

        AdvanceResult warm = store.warmUp(100.0, new ScriptedRandom(), asked).orElseThrow();

        assertThat(warm.area().time()).isEqualTo(100.0);
        assertThat(warm.area().activeEntity()).isEqualTo(new Turn(HERMIT, Room.SERVICE, 100.0));
        assertThat(asked.turns()).hasSize(1);
    }

    @Test
    void anAreaLeftWithASleeperByTheStairsStopsAtOnce() {
        Store store = room().put(HERMIT, Room.hermit().withActions(List.of("wait", "traverse")))
                .put(STAIRS, Stairs.down("stairs").withTo(PLACEHOLDER, "area:00000000-0000-4000-8000-0000000000a2")
                        .withPosition(new Position(8.5, 4.0)))
                .put(RAT, rat().withFoe(HERMIT).withPosition(new Position(5.5, 4.0)));
        AdvanceResult result = store.advance(Room.intent(new Traverse.Params(STAIRS).spec()),
                new ScriptedRandom(), new Asked(_ -> Sleep.specFor()));

        assertThat(result.departures()).hasSize(1);
        assertThat(result.area().time()).as("not on to when it would wake").isEqualTo(11.0);
        assertThat(result.area().activeEntity()).isNull();
    }

    @Test
    void whatOthersDoRunsOnPastASleeper() {
        Store store = room().put(RAT, rat().withActions(List.of("sleep")))
                .put(GOBLIN, Room.state("""
                        {"resourceKind":"entity","entityKind":"fixed","prototype":"pillar","name":"pillar",
                         "position":{"x":1.0,"y":1.0},
                         "actions":["decay"],
                         "behaviour":{"kind":"repeat","actionSpec":{"type":"decay","params":{"duration":2.0}}}}"""));
        store.advance(Room.intent(Room.waitFor(5.0)), new ScriptedRandom(), new Asked(_ -> Sleep.specFor()));
        assertThat(store.has(GOBLIN)).as("others' actions run on past a sleeper").isFalse();
        assertThat(store.state(RAT).dormant()).isTrue();
    }
}
