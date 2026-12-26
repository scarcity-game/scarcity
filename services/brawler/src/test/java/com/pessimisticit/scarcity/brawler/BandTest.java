package com.pessimisticit.scarcity.brawler;

import static org.assertj.core.api.Assertions.assertThat;

import com.pessimisticit.scarcity.combat.Combat;
import com.pessimisticit.scarcity.controller.Choice.Situation;
import com.pessimisticit.scarcity.controller.Chooser;
import com.pessimisticit.scarcity.controller.Planner;
import com.pessimisticit.scarcity.controller.TurnFrame;
import com.pessimisticit.scarcity.world.engine.AdvanceResult;
import com.pessimisticit.scarcity.world.engine.AreaSnapshot;
import com.pessimisticit.scarcity.world.engine.Decider;
import com.pessimisticit.scarcity.world.engine.Engine;
import com.pessimisticit.scarcity.world.engine.Intent;
import com.pessimisticit.scarcity.world.engine.Write;
import com.pessimisticit.scarcity.world.model.ActionSpec;
import com.pessimisticit.scarcity.world.model.Area;
import com.pessimisticit.scarcity.world.model.Controller;
import com.pessimisticit.scarcity.world.model.Creature;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Heard;
import com.pessimisticit.scarcity.world.model.Materials;
import com.pessimisticit.scarcity.world.model.Memory;
import com.pessimisticit.scarcity.world.model.Player;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.Prototypes;
import com.pessimisticit.scarcity.world.model.Turn;
import com.pessimisticit.scarcity.world.model.TurnAnswer;
import com.pessimisticit.scarcity.world.model.rules.AreaView;
import com.pessimisticit.scarcity.world.model.rules.LookRound;
import com.pessimisticit.scarcity.world.model.rules.Step;
import com.pessimisticit.scarcity.world.model.rules.Wait;
import com.pessimisticit.scarcity.world.model.rules.Yell;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.SplittableRandom;
import java.util.TreeMap;
import java.util.function.Consumer;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.ConfigDataApplicationContextInitializer;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

/**
 * A band of goblins played by brawler's own settings and beans through the engine, in one half of a walled room 40 by
 * 12 m with a gap in the wall across its middle; the hero is in the other half.
 */
class BandTest {

    private static final String AREA = "area:00000000-0000-4000-8000-000000000002";
    private static final String HERO = "entity:00000000-0000-4000-8000-000000000001";
    private static final Controller USER = new Controller.User("00000000-0000-4000-8000-0000000000aa");
    private static final int GOBLINS = 5;
    private static final double RANGE = 8.0;

    /** The room, moved on by one advance after another. */
    private static final class Band implements Decider {

        private final Planner planner;
        private final Map<String, Entity> entities = new TreeMap<>();
        private final Map<String, Memory> memories = new HashMap<>();
        private final SplittableRandom rng = new SplittableRandom(5);
        private Area area;
        private long nextSeq = 1;
        private int turns;

        Band(Chooser chooser, Position hero) {
            this.planner = new Planner(chooser, 1.0);
            this.area = new Area("room", 0.0, 0, new Turn(HERO, USER, 0.0), List.of()).withId(AREA).withVersion(1);
            put(HERO, new Player("human", "hero").withMass(70_000.0).withRadius(0.3).withDamageable(true).withSpeed(1.0)
                    .withHp(1000.0).withMaxHp(1000.0).withActions(List.of("step", "wait", "yell")).withController(USER)
                    .withPosition(hero));
            for (int i = 0; i < GOBLINS; i++) {
                put(id(10 + i), ((Creature) Prototypes.standard().get("goblin"))
                        .withPosition(new Position(4.0 + 2 * i, 3.0 + i)));
            }
            double[][] walls = {
                    {-1, -1, 41, 0}, {-1, 12, 41, 13}, {-1, -1, 0, 13}, {40, -1, 41, 13}, {20, -1, 20.5, 10}};
            for (int i = 0; i < walls.length; i++) {
                double[] wall = walls[i];
                put(id(90 + i), Materials.standard().get("granite").wall(List.of(new Position(wall[0], wall[1]),
                        new Position(wall[2], wall[1]), new Position(wall[2], wall[3]),
                        new Position(wall[0], wall[3]))));
            }
        }

        private static String id(int number) {
            return "entity:00000000-0000-4000-8000-0000000000" + number;
        }

        private void put(String id, Entity entity) {
            entities.put(id, entity.withId(id).withVersion(1));
        }

        @Override
        public boolean decides(Controller controller) {
            return controller instanceof Controller.Service;
        }

        @Override
        public Optional<Decision> decide(AreaView view, Turn turn) {
            turns++;
            String id = turn.entity();
            Entity self = view.peek(id).withId(id);
            LookRound look = new LookRound(self, RANGE, view.time(), view.entities().values(), List.of());
            Map<String, Entity> told = new TreeMap<>();
            view.entities().forEach((other, entity) -> {
                if (!other.equals(id) && !entity.overlap() && (entity.polygon() != null || look.perceives(entity))) {
                    told.put(other, entity.withId(other));
                }
            });
            List<Entity> foes = told.values().stream().filter(other -> other instanceof Creature && other.damageable()
                    && view.factions().hostile(self, other)).toList();
            Memory memory = look.sight().remembered(memories.getOrDefault(id, Memory.NONE), foes, turn.since());
            told.put(id, self);
            TurnAnswer answer = planner.decide(new Situation(new TurnFrame(AREA, id, 1, turn.since()), self,
                    AreaView.of(AREA, new Area("room", turn.since()), told), view.factions(), memory)).answer();
            memories.put(id, answer.mind() == null ? memory : memory.withMind(answer.mind()));
            return Optional.of(new Decision(answer.actionSpec(), answer.reported()));
        }

        @Override
        public void heard(String id, Heard heard) {
            memories.merge(id, Memory.NONE.hearing(heard), (before, _) -> before.hearing(heard));
        }

        /** The hero does {@code actionSpec}, and the area runs to its next turn. */
        void act(ActionSpec actionSpec) {
            AdvanceResult result = new Engine(Combat.standard(), this).advance(AreaSnapshot.of(area,
                    List.copyOf(entities.values())), Intent.of(HERO, actionSpec, USER), rng, nextSeq);
            area = result.area();
            nextSeq = result.lastSeq() + 1;
            for (Write write : result.writes()) {
                if (write.op() == Write.Op.DESTROYED) {
                    entities.remove(write.id());
                } else if (!write.cell() && !write.item()) {
                    entities.put(write.id(), write.entity());
                }
            }
        }

        void waitFor(int seconds) {
            for (int i = 0; i < seconds; i++) {
                act(Wait.INSTANCE.spec(new Wait.Params(1.0)));
            }
        }

        void goTo(double x, double y) {
            act(Step.INSTANCE.spec(new Step.Params(new Position(x, y))));
        }

        long asleep() {
            return entities.values().stream().filter(Entity::dormant).count();
        }
    }

    private static void play(Position hero, Consumer<Band> play) {
        new ApplicationContextRunner().withInitializer(new ConfigDataApplicationContextInitializer())
                .withUserConfiguration(YellWeightTest.Beans.class)
                .run(context -> play.accept(new Band(context.getBean(Chooser.class), hero)));
    }

    @Test
    void aBandLeftAloneFallsAsleepAndThenCostsNoTurn() {
        play(new Position(35.0, 1.0), band -> {
            band.waitFor(40);
            assertThat(band.asleep()).isEqualTo(GOBLINS);
            int turns = band.turns;
            band.waitFor(300);
            assertThat(band.turns).isEqualTo(turns);
            assertThat(band.asleep()).isEqualTo(GOBLINS);
        });
    }

    @Test
    void aBandThatFoughtSettlesAgainOnceItsFoeIsGone() {
        play(new Position(35.0, 1.0), band -> {
            band.waitFor(40);
            assertThat(band.asleep()).isEqualTo(GOBLINS);
            band.goTo(32.0, 4.0);
            band.goTo(28.5, 7.5);
            band.goTo(25.0, 11.0);
            band.goTo(21.0, 11.0);
            band.act(Yell.specFor());
            band.waitFor(30);
            assertThat(band.asleep()).as("they came, and yelled and struck").isZero();
            assertThat(band.entities.get(HERO).hp()).isLessThan(1000.0);

            // The hero gets away, beyond the goblins' sight and too far to be heard.
            band.put(HERO, band.entities.get(HERO).withPosition(new Position(39.0, 1.0)));
            band.waitFor(150);
            assertThat(band.asleep()).isEqualTo(GOBLINS);
        });
    }
}
