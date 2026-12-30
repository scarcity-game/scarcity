package com.pessimisticit.scarcity.world.engine;

import static com.pessimisticit.scarcity.world.engine.Room.HERMIT;
import static com.pessimisticit.scarcity.world.engine.Room.PILLAR;
import static com.pessimisticit.scarcity.world.engine.Room.RAT;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import com.pessimisticit.scarcity.combat.LineAttack;
import com.pessimisticit.scarcity.combat.MeleeAttack;
import com.pessimisticit.scarcity.world.model.ActionInProgress;
import com.pessimisticit.scarcity.world.model.Draw;
import com.pessimisticit.scarcity.world.model.Stash;
import com.pessimisticit.scarcity.world.model.Timing;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/**
 * A throw worked through (docs/actions.md, "Events") and the
 * throw tree in docs/log.md, scripted draw by draw.
 */
class ThrowTreeTest {

    /** Time 10: the hermit idle, the rat in a wait that ends at 11 (its start is seq 15), the log at seq 20. */
    private static Store example() {
        return Room.armed(Room.walled(10.0))
                .put(PILLAR, Room.pillar())
                .put(RAT, Room.rat(Room.repeatWait(1.0)).withAction(new ActionInProgress("wait",
                        Room.object("{\"duration\":1.0}"), 10.0, 11.0, Timing.NONE, 15L)))
                .logFrom(20, Map.of(15L, 15L));
    }

    /** {@code seq kind subject <- cause}; the subject is the resource or the effect type. */
    private static List<String> tree(List<LogEntry> log) {
        return log.stream().map(logEntry -> logEntry.seq() + " " + logEntry.kind().wire() + " "
                + (logEntry instanceof EffectEntry effect ? effect.loggedEffect().type() : name(logEntry.resource()))
                + " <- " + logEntry.cause()).toList();
    }

    private static String name(String id) {
        return Map.of(HERMIT, "hermit", RAT, "rat", PILLAR, "pillar").getOrDefault(id, "new");
    }

    /** A 30 g pebble from a thrower with no attributes; every hit on what stands still crushes. The draw's z is 0.4. */
    private static final double MEAN =
            MeleeAttack.CRUSHING_DAMAGE * LineAttack.THROWN_DAMAGE * Math.sqrt(0.03);
    private static final double SD = MeleeAttack.DAMAGE_SD * MEAN;
    private static final double DAMAGE = MEAN + 0.4 * SD;
    /** An accuracy of 1 against a pillar that is big and stands still. */
    private static final double HIT = Math.log(1.0
            / (Math.pow(MeleeAttack.REFERENCE_RADIUS / 0.5, MeleeAttack.SIZE_POWER) * MeleeAttack.IMMOBILE));

    @Test
    void aThrowThatHitsAndBreaksIsOneTreeAndTheRatStillActs() {
        Store store = example();
        ScriptedRandom rng = new ScriptedRandom().normal(0.0, 0.4).uniform(0.9, 0.1);
        AdvanceResult result = store.advance(Room.intent(Room.throwPebble()), rng);

        assertThat(tree(result.log())).containsExactly(
                "20 intent hermit <- null",
                "21 action-start hermit <- 20",
                "22 effect line-attack <- 21",
                "23 effect discover-skill <- 22",
                "24 effect damage <- 22",
                "25 effect break <- 22",
                "26 effect settle <- 25",
                "27 effect create-item <- 26",
                "28 effect noise <- 22",
                "29 action-end rat <- 15",
                "30 action-start rat <- null",
                "31 action-end hermit <- 21",
                "32 action-end rat <- 30",
                "33 action-start rat <- null");
        assertThat(result.log().subList(0, 9)).allMatch(logEntry -> logEntry.root() == 20);
        assertThat(result.log().subList(0, 9))
                .as("the pebble lands at once")
                .allMatch(logEntry -> logEntry.time() == 10.0);
        assertThat(result.log().get(9).root()).isEqualTo(15);
        assertThat(rng.exhausted()).isTrue();

        assertThat(result.log()).flatExtracting(LogEntry::draws).containsExactly(
                new LoggedDraw("hit", new Draw.Gaussian(HIT, MeleeAttack.HIT_SD, null, HIT)),
                new LoggedDraw("damage",
                        new Draw.SplitGaussian(MEAN, SD, SD, new Draw.Truncate(0.0, Double.MAX_VALUE), DAMAGE)));
        assertThat(result.area().time()).isEqualTo(12.0);
        assertThat(store.state(PILLAR).hp()).isCloseTo(100.0 - DAMAGE, within(1e-12));
    }

    @Test
    void thePebblesRubbleLiesInANewStashWhereItLanded() {
        Store store = example();
        AdvanceResult result = store.advance(Room.intent(Room.throwPebble()),
                new ScriptedRandom().normal(0.0, 0.4).uniform(0.9, 0.1));

        EffectEntry settle = Entries.as(result.log().get(6), EffectEntry.class);
        String stash = settle.changes().getFirst().id();
        assertThat(result.log().stream()
                .flatMap(logEntry -> logEntry.changes().stream())
                .filter(change -> change.op() == LogChange.Op.CREATED))
                .as("only the stash and its rubble").extracting(LogChange::type).containsExactly("entity", "item");
        assertThat(settle.result().get("stash").asString()).isEqualTo(stash);
        assertThat(settle.result().get("newStash").asBoolean()).isTrue();
        LogChange made = result.log().get(7).changes().getFirst();
        assertThat(made.type()).isEqualTo("item");
        assertThat(made.parent()).isEqualTo(stash);
        assertThat(store.state(stash).position().x()).as("the pillar's near side").isCloseTo(5.5, within(1e-9));
        assertThat(result.created()).containsExactly(stash);
        assertThat(result.destroyed()).isEmpty();
        assertThat(result.writes())
                .extracting(Write::id)
                .containsExactly(PILLAR, HERMIT, RAT, stash, Room.PEBBLES, made.id());
        assertThat(result.write(stash).orElseThrow().version()).as("made, then its first item: one bump").isEqualTo(2L);
        assertThat(store.state(stash)).isInstanceOf(Stash.class);
        assertThat(store.state(stash).radius()).as("a 30 g pile: the smallest radius").isEqualTo(Stash.radiusFor(30.0));
        assertThat(store.state(stash).mass()).as("its one item's").isEqualTo(30.0);
        assertThat(store.state(stash).actionInProgress()).as("nothing decays").isNull();
        assertThat(store.itemsIn(stash).values()).singleElement().satisfies(item -> {
            assertThat(item.prototype()).isEqualTo("rubble");
            assertThat(item.mass()).as("the pebble's mass").isEqualTo(30.0);
        });
        assertThat(store.itemsIn(HERMIT).get(Room.PEBBLES).count()).isEqualTo(499.0);
        assertThat(store.state(RAT).actionInProgress().end()).as("pending for the next advance").isEqualTo(13.0);
    }

    @Test
    void rubbleLandingInTheSameStashStacksOntoTheRubbleThere() {
        Store store = example();
        store.advance(Room.intent(Room.throwPebble()), new ScriptedRandom().normal(0.0, 0.4).uniform(0.9, 0.1));
        String stash = Entries.effects(store.log(), "settle").getFirst().changes().getFirst().id();
        String rubble = store.itemsIn(stash).firstKey();

        AdvanceResult result = store.advance(Room.intent(Room.throwPebble()),
                new ScriptedRandom().normal(0.0, 0.4).uniform(0.9, 0.1));
        EffectEntry settle = Entries.effects(result.log(), "settle").getFirst();
        assertThat(settle.result().get("newStash").asBoolean()).isFalse();
        EffectEntry stack = Entries.as(result.log().get(result.log().indexOf(settle) + 1), EffectEntry.class);
        assertThat(stack.loggedEffect().type()).isEqualTo("stack");
        assertThat(stack.result().get("massAfter").asDouble()).isEqualTo(60.0);
        assertThat(result.created()).isEmpty();
        assertThat(result.write(stash).orElseThrow().version())
                .as("its mass grew with its items', logged as a change")
                .isEqualTo(3L);
        assertThat(store.state(stash).mass()).as("its items' total").isEqualTo(60.0);
        assertThat(store.state(stash).radius()).as("a 60 g pile is still the smallest")
                .isEqualTo(Stash.radiusFor(60.0)).isEqualTo(Stash.MIN_RADIUS);
        assertThat(result.log().stream().flatMap(logEntry -> logEntry.changes().stream()))
                .anyMatch(change -> change.id().equals(stash) && change.op() == LogChange.Op.CHANGED);
        assertThat(result.write(rubble).orElseThrow().version()).isEqualTo(2L);
        assertThat(store.itemsIn(stash)).containsOnlyKeys(rubble);
        assertThat(store.itemsIn(stash).get(rubble).mass()).isEqualTo(60.0);
        assertThat(stack.root()).as("under the second throw").isEqualTo(result.log().getFirst().seq());
    }

    @Test
    void aPebbleThatMissesAndDoesNotBreakLiesByItsTargetAsAPebble() {
        Store store = example();
        AdvanceResult result = store.advance(Room.intent(Room.throwPebble()),
                new ScriptedRandom().normal(-10.0).uniform(0.9));

        assertThat(Entries.effects(result.log(), "damage")).isEmpty();
        assertThat(store.state(PILLAR).hp()).isEqualTo(100.0);
        String stash = result.created().getFirst();
        assertThat(store.state(stash)).isInstanceOf(Stash.class);
        assertThat(store.itemsIn(stash).values()).singleElement().satisfies(item -> {
            assertThat(item.prototype()).isEqualTo("pebble");
            assertThat(item.count()).isEqualTo(1.0);
            assertThat(item.mass()).isEqualTo(30.0);
        });
        assertThat(Entries.of(result.log(), ActionEntry.class))
                .noneMatch(actionEntry -> actionEntry.actionInProgress().type().equals("decay"));
    }
}
