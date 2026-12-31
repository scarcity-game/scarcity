package com.pessimisticit.scarcity.world.engine;

import static com.pessimisticit.scarcity.world.engine.Room.HERMIT;
import static com.pessimisticit.scarcity.world.engine.Room.PEBBLES;
import static com.pessimisticit.scarcity.world.engine.Room.RAT;
import static org.assertj.core.api.Assertions.assertThat;

import com.pessimisticit.scarcity.combat.Throw;
import com.pessimisticit.scarcity.world.model.ActionSpec;
import com.pessimisticit.scarcity.world.model.Compass;
import com.pessimisticit.scarcity.world.model.Controller;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.Turn;
import com.pessimisticit.scarcity.world.model.UnseenAttack;
import com.pessimisticit.scarcity.world.model.rules.AreaView;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * What the target of an attack learns of it (docs/actions.md, "Unseen attacks"): the hermit throws a pebble from 5 m
 * east of one who sees 2 m, or farther.
 */
class UnseenAttackTest {

    private static final String TARGET = "entity:00000000-0000-4000-8000-000000000007";
    private static final Controller BRAWLER = new Controller.Service("brawler");

    /** Has the mobs wait, and notes what they are told of attacks. */
    private static final class Waiting implements Decider {
        private final List<UnseenAttack> attacks = new ArrayList<>();

        @Override
        public boolean decides(Controller controller) {
            return BRAWLER.equals(controller);
        }

        @Override
        public Optional<Decision> decide(AreaView areaView, Turn turn) {
            return Optional.of(new Decision(Room.waitFor(1.0), null));
        }

        @Override
        public void attacked(String id, UnseenAttack unseenAttack) {
            assertThat(id).isEqualTo(RAT);
            attacks.add(unseenAttack);
        }
    }

    private static Entity userCreature(double vision) {
        return Room.state("""
                {"resourceKind":"entity","entityKind":"player","prototype":"hero","name":"hero",
                 "position":{"x":3.0,"y":4.0},"speed":1.0,"mass":70000.0,"radius":0.3,"hp":100.0,"maxHp":100.0,
                 "damageable":true,"vision":%s,"actions":["step","wait"],
                 "controller":{"kind":"user","sub":"00000000-0000-4000-8000-0000000000aa"}}""".formatted(vision));
    }

    private static Entity mob(double vision) {
        return Room.rat(null).withController(BRAWLER).withRadius(0.3).withDamageable(true).withHp(100.0)
                .withMaxHp(100.0).withVision(vision).withPosition(new Position(
                        3.0, 4.0));
    }

    private static AdvanceResult throwAt(Store store, String target, double hit, Decider decider) {
        ActionSpec thrown = Throw.specFor(PEBBLES, target);
        return store.advance(Room.intent(thrown), new ScriptedRandom().normal(hit, 0.4).uniform(0.9, 0.9), decider);
    }

    private static List<String> feels(List<LogEntry> log) {
        return log.stream().filter(EffectEntry.class::isInstance).map(EffectEntry.class::cast)
                .filter(effect -> effect.loggedEffect().type().equals("feel"))
                .map(effect -> effect.loggedEffect().params().toString()).toList();
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void aUsersCreatureLearnsTheDirectionAndNothingElse(boolean hit) {
        Store store = Room.armed(Room.walled(0.0)).put(TARGET, userCreature(2.0));
        AreaSnapshot snapshot = store.snapshot();
        SeenArea known = Fog.fresh(snapshot).seen();

        AdvanceResult result = throwAt(store, TARGET, hit ? 9.0 : -9.0, new Waiting());

        List<SeenEntry> seen = Fog.over(snapshot, known).follow(result).log();
        assertThat(seen).filteredOn(entry -> entry.body().path("loggedEffect").path("type").asString("")
                .equals("feel")).singleElement().satisfies(entry -> {
                    assertThat(entry.body().path("loggedEffect").path("params").toString()).isEqualTo(
                            "{\"target\":\"%s\",\"direction\":\"east\",\"hit\":%s}".formatted(TARGET, hit));
                    assertThat(entry.body().toString()).doesNotContain(HERMIT);
                });
        assertThat(store.state(TARGET).hp() < 100.0).isEqualTo(hit);
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void aMobLearnsItIntoItsMemory(boolean hit) {
        Store store = Room.armed(Room.walled(0.0)).put(RAT, mob(2.0));
        Waiting waiting = new Waiting();

        AdvanceResult result = throwAt(store, RAT, hit ? 9.0 : -9.0, waiting);

        assertThat(waiting.attacks).containsExactly(new UnseenAttack(Compass.EAST, 0.0));
        assertThat(feels(result.log())).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void oneThatSeesItsAttackerIsToldNothingAndNorIsAnNpc(boolean hit) {
        Waiting waiting = new Waiting();
        Store user = Room.armed(Room.walled(0.0)).put(TARGET, userCreature(8.0));
        assertThat(feels(throwAt(user, TARGET, hit ? 9.0 : -9.0, waiting).log())).isEmpty();
        Store seeing = Room.armed(Room.walled(0.0)).put(RAT, mob(8.0));
        throwAt(seeing, RAT, hit ? 9.0 : -9.0, waiting);
        Store npc = Room.armed(Room.walled(0.0)).put(TARGET, Room.hermit().withRadius(0.3).withDamageable(true)
                .withHp(100.0).withMaxHp(100.0).withVision(2.0)
                .withPosition(new Position(3.0, 4.0)));
        assertThat(feels(throwAt(npc, TARGET, hit ? 9.0 : -9.0, waiting).log())).isEmpty();
        assertThat(waiting.attacks).isEmpty();
    }
}
