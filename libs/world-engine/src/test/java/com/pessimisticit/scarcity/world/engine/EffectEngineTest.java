package com.pessimisticit.scarcity.world.engine;

import static com.pessimisticit.scarcity.world.engine.Room.AREA;
import static com.pessimisticit.scarcity.world.engine.Room.HERMIT;
import static com.pessimisticit.scarcity.world.engine.Room.PILLAR;
import static com.pessimisticit.scarcity.world.engine.Room.RAT;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.pessimisticit.scarcity.combat.Damage;
import com.pessimisticit.scarcity.combat.DamageRoll;
import com.pessimisticit.scarcity.world.engine.LogEntry.Kind;
import com.pessimisticit.scarcity.world.model.ActionInProgress;
import com.pessimisticit.scarcity.world.model.ActionSpec;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.Timing;
import com.pessimisticit.scarcity.world.model.rules.Action;
import com.pessimisticit.scarcity.world.model.rules.Actor;
import com.pessimisticit.scarcity.world.model.rules.Catalogue;
import com.pessimisticit.scarcity.world.model.rules.Create;
import com.pessimisticit.scarcity.world.model.rules.Destroy;
import com.pessimisticit.scarcity.world.model.rules.Effect;
import com.pessimisticit.scarcity.world.model.rules.EffectCall;
import com.pessimisticit.scarcity.world.model.rules.EffectContext;
import com.pessimisticit.scarcity.world.model.rules.Wait;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Create, destroy and cancel, and the cap, with test rules beside the standard ones. */
class EffectEngineTest {

    record Target(@JsonProperty(required = true) String target) {
    }

    /** An action on a {@link Target} that lasts 1.0 and has no effects but those its {@code onStart} gives. */
    abstract static class TargetAction implements Action<Target> {
        private final String name;
        private final Timing timing;

        TargetAction(String name, Timing timing) {
            this.name = name;
            this.timing = timing;
        }

        @Override
        public String name() {
            return name;
        }

        @Override
        public Class<Target> params() {
            return Target.class;
        }

        @Override
        public Timing timing() {
            return timing;
        }

        @Override
        public double duration(Target params, Actor self) {
            return 1.0;
        }
    }

    /** {@code smite}: at its start, damages the target and then destroys it. */
    static final class Smite extends TargetAction {
        static final Smite INSTANCE = new Smite();

        private Smite() {
            super("smite", Timing.START);
        }

        @Override
        public List<EffectCall<?>> onStart(Target params, Actor self) {
            return List.of(
                    Damage.INSTANCE.call(Damage.Params.of(params.target(), new Position(0.0, 0.0),
                            new DamageRoll(1.0, 0.1, 0.1, 0.0, 2.0), DamageTypes.BLUDGEONING)),
                    Destroy.INSTANCE.call(new Destroy.Params(params.target())));
        }
    }

    /** {@code strike}: at its start, damages the target. */
    static final class Strike extends TargetAction {
        static final Strike INSTANCE = new Strike();

        private Strike() {
            super("strike", Timing.START);
        }

        @Override
        public List<EffectCall<?>> onStart(Target params, Actor self) {
            return List.of(Damage.INSTANCE.call(Damage.Params.of(params.target(), new Position(0.0, 0.0),
                    new DamageRoll(1.0, 0.1, 0.1, 0.0, 2.0), DamageTypes.BLUDGEONING)));
        }
    }

    /** {@code echo}: triggers itself, forever. */
    static final class Echo implements Effect<Target> {
        static final Echo INSTANCE = new Echo();

        @Override
        public String name() {
            return "echo";
        }

        @Override
        public Class<Target> params() {
            return Target.class;
        }

        @Override
        public void run(Target params, EffectContext ctx) {
            ctx.trigger(call(params));
        }
    }

    /** {@code shout}: sets off an echo at its start. */
    static final class Shout extends TargetAction {
        static final Shout INSTANCE = new Shout();

        private Shout() {
            super("shout", Timing.START);
        }

        @Override
        public List<EffectCall<?>> onStart(Target params, Actor self) {
            return List.of(Echo.INSTANCE.call(params));
        }
    }

    /** {@code conjure}: creates a rat at (1, 1) that starts a wait of 0.5. */
    static final class Conjure extends TargetAction {
        static final Conjure INSTANCE = new Conjure();

        private Conjure() {
            super("conjure", Timing.NONE);
        }

        @Override
        public List<EffectCall<?>> onStart(Target params, Actor self) {
            Entity rat = Room.rat(null).withPosition(new Position(1, 1));
            return List.of(Create.INSTANCE.call(new Create.Params(params.target(), rat,
                    Wait.INSTANCE.spec(new Wait.Params(0.5)))));
        }
    }

    private static final Catalogue RULES = Catalogue.of(
            List.of(Wait.INSTANCE, Smite.INSTANCE, Strike.INSTANCE, Shout.INSTANCE, Conjure.INSTANCE),
            List.of(Destroy.INSTANCE, Damage.INSTANCE, Create.INSTANCE, Echo.INSTANCE));

    private static Store store() {
        Entity wizard = Room.state("""
                {"resourceKind":"entity","entityKind":"npc","prototype":"wizard","name":"wizard",
                 "position":{"x":8.0,"y":4.0},
                 "actions":["wait","smite","strike","shout","conjure"],
                 "controller":{"kind":"service","principal":"hermit"}}""");
        Entity rat = Room.rat(Room.repeatWait(1.0)).withAction(new ActionInProgress("wait",
                Room.object("{\"duration\":1.0}"), 10.0, 11.0, Timing.NONE, null));
        return new Store(Room.area(10.0), RULES).put(PILLAR, Room.pillar()).put(HERMIT, wizard).put(RAT, rat);
    }

    private static ActionSpec at(String action, String target) {
        return new ActionSpec(action, Room.object("{\"target\":\"" + target + "\"}"));
    }

    /** The store, with the rat damageable and at 5 hp. */
    private static Store woundableRatStore() {
        Store store = store();
        store.put(RAT, store.state(RAT).withDamageable(true).withHp(5.0));
        return store;
    }

    /** Advances one intent, {@code action} on {@code target}, with the draws set to their mean. */
    private static AdvanceResult advance(Store store, String action, String target) {
        return store.advance(Room.intent(at(action, target)), new ScriptedRandom().uniform(0.9).normal(0.0));
    }

    @Test
    void anEffectChangesAnEntityInTheMiddleOfItsAction() {
        Store store = woundableRatStore();
        AdvanceResult result = advance(store, "strike", RAT);

        EffectEntry damage = Entries.as(result.log().get(2), EffectEntry.class);
        assertThat(damage.loggedEffect().type()).isEqualTo("damage");
        assertThat(damage.changes()).singleElement().satisfies(change -> {
            assertThat(change.id()).isEqualTo(RAT);
            Entity hit = (Entity) change.state();
            assertThat(hit.hp()).isEqualTo(4.0);
            assertThat(hit.actionInProgress().type()).isEqualTo("wait");
            assertThat(hit.actionInProgress().end()).isEqualTo(11.0);
        });
        assertThat(Entries.of(result.log(), ActionEndEntry.class, RAT))
                .noneMatch(logEntry -> logEntry.time() == 11.0 && logEntry.actionInProgress().seq() == null);
    }

    @Test
    void anEffectInterruptsTheActionOfTheEntityItActsUpon() {
        Store store = woundableRatStore();
        AdvanceResult result = advance(store, "strike", RAT);

        EffectEntry damage = Entries.as(result.log().get(2), EffectEntry.class);
        assertThat(damage.actedUpon()).containsExactly(new EffectEntry.ActedUpon(RAT, true));
        ActionInterruptedEntry interrupted = Entries.of(result.log(), ActionInterruptedEntry.class).getFirst();
        assertThat(interrupted.resource()).isEqualTo(RAT);
        assertThat(interrupted.cause()).isEqualTo(damage.seq());
        assertThat(interrupted.time()).isEqualTo(10.0);
        assertThat(interrupted.actionInProgress().type()).isEqualTo("wait");
        assertThat(result.log()).as("the interrupted wait never ends; the behaviour starts the next one at once")
                .filteredOn(logEntry -> logEntry.kind() == Kind.ACTION_START && RAT.equals(logEntry.resource()))
                .first().satisfies(logEntry -> assertThat(logEntry.time()).isEqualTo(10.0));
    }

    @Test
    void anEffectOnAnEntityInRecoveryIsLoggedButInterruptsNothing() {
        Store store = store();
        store.put(RAT, store.state(RAT).withDamageable(true).withHp(5.0).withBehaviour(null)
                .withAction(new ActionInProgress("strike", Room.object("{\"target\":\"" + PILLAR + "\"}"), 10.0, 11.0,
                        Timing.START, null)));
        AdvanceResult result = advance(store, "strike", RAT);

        assertThat(Entries.as(result.log().get(2), EffectEntry.class).actedUpon())
                .containsExactly(new EffectEntry.ActedUpon(RAT, false));
        assertThat(result.log()).noneMatch(logEntry -> logEntry.kind() == Kind.ACTION_INTERRUPTED);
        assertThat(result.log())
                .anyMatch(logEntry -> logEntry.kind() == Kind.ACTION_END && RAT.equals(logEntry.resource()));
    }

    @Test
    void destroyingAnEntityCancelsItsActionWhichNeverEnds() {
        Store store = store();
        AdvanceResult result = advance(store, "smite", RAT);

        assertThat(result.log()).extracting(LogEntry::kind).containsExactly(Kind.INTENT, Kind.ACTION_START,
                Kind.EFFECT, Kind.EFFECT, Kind.ACTION_CANCELLED, Kind.ACTION_END);
        LogEntry destroy = result.log().get(3);
        ActionCancelledEntry cancelled = Entries.as(result.log().get(4), ActionCancelledEntry.class);
        assertThat(cancelled.cause()).isEqualTo(destroy.seq());
        assertThat(cancelled.resource()).isEqualTo(RAT);
        assertThat(cancelled.actionInProgress().end()).isEqualTo(11.0);
        assertThat(result.log())
                .noneMatch(logEntry -> logEntry.kind() == Kind.ACTION_END && RAT.equals(logEntry.resource()));
        assertThat(result.destroyed()).containsExactly(RAT);
        assertThat(store.has(RAT)).isFalse();
    }

    @Test
    void anEntityChangedThenDestroyedInOneAdvanceLogsNoVersion() {
        Store store = store();
        AdvanceResult result = advance(store, "smite", PILLAR);

        EffectEntry damage = Entries.as(result.log().get(2), EffectEntry.class);
        assertThat(damage.loggedEffect().type()).isEqualTo("damage");
        assertThat(damage.changes()).singleElement().satisfies(change -> {
            assertThat(change.id()).isEqualTo(PILLAR);
            assertThat(change.version()).isNull();
            assertThat(((Entity) change.state()).hp()).isEqualTo(99.0);
        });
        assertThat(result.log().get(3).changes()).containsExactly(LogChange.destroyed(PILLAR));
        assertThat(result.write(PILLAR)).contains(new Write(PILLAR, Write.Op.DESTROYED, null, null));
        assertThat(result.log()).noneMatch(logEntry -> logEntry.kind() == Kind.ACTION_CANCELLED);
    }

    @Test
    void aCreatedEntityStartsItsActionAndIsWrittenOnceAsCreated() {
        Store store = store();
        AdvanceResult result = store.advance(Room.intent(at("conjure", AREA)), new ScriptedRandom());

        String created = result.created().getFirst();
        LogEntry create = result.log().get(2);
        assertThat(create.changes()).singleElement().satisfies(change -> {
            assertThat(change.op()).isEqualTo(LogChange.Op.CREATED);
            assertThat(change.version()).isEqualTo(1L);
            assertThat(change.parent()).isEqualTo(AREA);
        });
        LogEntry start = result.log().get(3);
        assertThat(start.resource()).isEqualTo(created);
        assertThat(start.cause()).isEqualTo(create.seq());
        LogEntry end = result.log().stream()
                .filter(logEntry -> logEntry.kind() == Kind.ACTION_END && created.equals(logEntry.resource()))
                .findFirst()
                .orElseThrow();
        assertThat(end.time()).isEqualTo(10.5);
        assertThat(end.root()).isEqualTo(result.log().getFirst().seq());
        assertThat(result.write(created)).hasValueSatisfying(write -> {
            assertThat(write.op()).isEqualTo(Write.Op.CREATED);
            assertThat(write.version()).isEqualTo(1L);
            assertThat(write.entity().idle()).isTrue();
        });
        assertThat(created).startsWith("entity:");
    }

    @Test
    void aRuleThatNeverStopsFailsTheAdvance() {
        Store store = store();
        assertThatThrownBy(() -> store.advance(Room.intent(at("shout", RAT)), new ScriptedRandom()))
                .isInstanceOf(RunawayAdvance.class)
                .hasMessage("the advance of " + AREA + " processed more than 100000 events and effects;"
                        + " a rule never stops");
        assertThat(store.log()).isEmpty();
    }
}
