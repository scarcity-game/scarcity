package com.pessimisticit.scarcity.world.engine;

import static com.pessimisticit.scarcity.world.engine.Room.ORBITER;
import static com.pessimisticit.scarcity.world.engine.Room.PILLAR;
import static com.pessimisticit.scarcity.world.engine.Room.RAT;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import com.pessimisticit.scarcity.world.model.ActionInProgress;
import com.pessimisticit.scarcity.world.model.Draw;
import com.pessimisticit.scarcity.world.model.Stash;
import com.pessimisticit.scarcity.world.model.Timing;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/**
 * The example in docs/actions.md ("Order at the same game time") and the
 * throw tree in docs/log.md, scripted draw by draw.
 */
class ThrowTreeTest {

    /** Time 10: the orbiter idle, the rat in a wait that ends at 11 (its start is seq 15), the log at seq 20. */
    private static Store example() {
        return Room.walled(10.0)
                .put(PILLAR, Room.pillar())
                .put(ORBITER, Room.orbiter())
                .put(RAT, Room.rat(Room.repeatWait(1.0)).withAction(new ActionInProgress("wait",
                        Room.object("{\"duration\":1.0}"), 10.0, 11.0, Timing.NONE, 15L, null)))
                .logFrom(20, Map.of(15L, 15L));
    }

    /** {@code seq kind subject <- cause}; the subject is the resource or the effect type. */
    private static List<String> tree(List<LogEntry> log) {
        return log.stream().map(e -> e.seq() + " " + e.kind().wire() + " "
                + (e instanceof EffectEntry effect ? effect.loggedEffect().type() : name(e.resource())) + " <- " + e.cause()).toList();
    }

    private static String name(String id) {
        return Map.of(ORBITER, "orbiter", RAT, "rat", PILLAR, "pillar").getOrDefault(id, "new");
    }

    @Test
    void aThrowThatHitsAndBreaksIsOneTreeAndTheRatStillActs() {
        Store store = example();
        ScriptedRandom rng = new ScriptedRandom().normal(0.0, 0.0, 0.4).uniform(0.1);
        AdvanceResult r = store.advance(Room.intent(Room.throwAt(5.0, 4.0, 0.1)), rng);

        assertThat(tree(r.log())).containsExactly(
                "20 intent orbiter <- null",
                "21 action-start orbiter <- 20",
                "22 effect line-attack <- 21",
                "23 effect damage <- 22",
                "24 effect break <- 22",
                "25 effect settle <- 24",
                "26 effect create-item <- 25",
                "27 action-end rat <- 15",
                "28 action-start rat <- null",
                "29 action-end orbiter <- 21",
                "30 action-end rat <- 28",
                "31 action-start rat <- null");
        assertThat(r.log().subList(0, 7)).allMatch(e -> e.root() == 20);
        assertThat(r.log().subList(0, 7)).as("the projectile lands at once").allMatch(e -> e.time() == 10.0);
        assertThat(r.log().get(7).root()).isEqualTo(15);
        assertThat(rng.exhausted()).isTrue();

        assertThat(r.log().get(2).draws()).containsExactly(
                new LoggedDraw("scatter", new Draw.Gaussian(0.0, 0.1, null, 0.0)), new LoggedDraw("mass", varied(30.0)));
        assertThat(r.log().get(3).draws()).containsExactly(new LoggedDraw("damage",
                new Draw.Gaussian(2.0, 0.5, new Draw.Truncate(0.5, 4.0), 2.2)));
        assertThat(r.log().get(4).draws()).containsExactly(
                new LoggedDraw("break", new Draw.Bernoulli(0.5, 0.1, true)));
        assertThat(r.area().time()).isEqualTo(12.0);
        assertThat(store.state(PILLAR).hp()).isCloseTo(97.8, within(1e-12));
    }

    @Test
    void noProjectileIsMadeAndItsRubbleLiesInANewStashWhereItLanded() {
        Store store = example();
        AdvanceResult r = store.advance(Room.intent(Room.throwAt(5.0, 4.0, 0.1)),
                new ScriptedRandom().normal(0.0, 0.0, 0.4).uniform(0.1));

        EffectEntry settle = Entries.as(r.log().get(5), EffectEntry.class);
        String stash = settle.changes().getFirst().id();
        assertThat(r.log().stream().flatMap(e -> e.changes().stream()).filter(c -> c.op() == LogChange.Op.CREATED))
                .as("only the stash and its rubble").extracting(LogChange::type).containsExactly("entity", "item");
        assertThat(settle.result().get("stash").asString()).isEqualTo(stash);
        assertThat(settle.result().get("newStash").asBoolean()).isTrue();
        LogChange made = r.log().get(6).changes().getFirst();
        assertThat(made.type()).isEqualTo("item");
        assertThat(made.parent()).isEqualTo(stash);
        assertThat(store.state(stash).position().x()).as("the pillar's near side").isCloseTo(5.5, within(1e-9));
        assertThat(r.created()).containsExactly(stash);
        assertThat(r.destroyed()).isEmpty();
        assertThat(r.writes()).extracting(Write::id).containsExactly(PILLAR, ORBITER, RAT, stash, made.id());
        assertThat(r.write(stash).orElseThrow().version()).as("made, then its first item: one bump").isEqualTo(2L);
        assertThat(store.state(stash)).isInstanceOf(Stash.class);
        assertThat(store.state(stash).radius()).as("a 30 g pile: the smallest radius").isEqualTo(Stash.radiusFor(30.0));
        assertThat(store.state(stash).mass()).as("its one item's").isEqualTo(30.0);
        assertThat(store.state(stash).actionInProgress()).as("nothing decays").isNull();
        assertThat(store.itemsIn(stash).values()).singleElement().satisfies(item -> {
            assertThat(item.prototype()).isEqualTo("rubble");
            assertThat(item.mass()).as("the pebble's mass").isEqualTo(30.0);
        });
        assertThat(store.state(RAT).actionInProgress().end()).as("pending for the next advance").isEqualTo(13.0);
    }

    @Test
    void rubbleLandingInTheSameStashStacksOntoTheRubbleThere() {
        Store store = example();
        store.advance(Room.intent(Room.throwAt(5.0, 4.0, 0.1)), new ScriptedRandom().normal(0.0, 0.0, 0.4).uniform(0.1));
        String stash = Entries.effects(store.log(), "settle").getFirst().changes().getFirst().id();
        String rubble = store.itemsIn(stash).firstKey();

        AdvanceResult r = store.advance(Room.intent(Room.throwAt(5.0, 4.0, 0.1)),
                new ScriptedRandom().normal(0.0, 0.0, 0.4).uniform(0.1));
        EffectEntry settle = Entries.effects(r.log(), "settle").getFirst();
        assertThat(settle.result().get("newStash").asBoolean()).isFalse();
        EffectEntry stack = Entries.as(r.log().get(r.log().indexOf(settle) + 1), EffectEntry.class);
        assertThat(stack.loggedEffect().type()).isEqualTo("stack");
        assertThat(stack.result().get("massAfter").asDouble()).isEqualTo(60.0);
        assertThat(r.created()).isEmpty();
        assertThat(r.write(stash).orElseThrow().version()).as("its mass grew with its items', logged as a change").isEqualTo(3L);
        assertThat(store.state(stash).mass()).as("its items' total").isEqualTo(60.0);
        assertThat(store.state(stash).radius()).as("a 60 g pile is still the smallest")
                .isEqualTo(Stash.radiusFor(60.0)).isEqualTo(Stash.MIN_RADIUS);
        assertThat(r.log().stream().flatMap(e -> e.changes().stream()))
                .anyMatch(c -> c.id().equals(stash) && c.op() == LogChange.Op.CHANGED);
        assertThat(r.write(rubble).orElseThrow().version()).isEqualTo(2L);
        assertThat(store.itemsIn(stash)).containsOnlyKeys(rubble);
        assertThat(store.itemsIn(stash).get(rubble).mass()).isEqualTo(60.0);
        assertThat(stack.root()).as("under the second throw").isEqualTo(r.log().getFirst().seq());
    }

    @Test
    void aMissHitsTheWallAndAPebbleThatDoesNotBreakLiesThereAsAPebble() {
        Store store = example();
        AdvanceResult r = store.advance(Room.intent(Room.throwAt(5.0, 4.0, 0.1)),
                new ScriptedRandom().normal(10.0, 0.0).uniform(0.9));

        // The pebble hits a wall, which has no hp: the damage is skipped.
        assertThat(Entries.effects(r.log(), "damage"))
                .singleElement().satisfies(e -> {
                    assertThat(Room.walls()).containsKey(e.loggedEffect().params().get("target").asString());
                    assertThat(e.result().get("skipped").asString()).isEqualTo("no hp");
                });
        assertThat(r.write(PILLAR)).isEmpty();
        String stash = r.created().getFirst();
        assertThat(store.state(stash)).isInstanceOf(Stash.class);
        assertThat(store.itemsIn(stash).values()).singleElement().satisfies(item -> {
            assertThat(item.prototype()).isEqualTo("pebble");
            assertThat(item.count()).isEqualTo(1.0);
            assertThat(item.mass()).isEqualTo(30.0);
        });
        assertThat(Entries.of(r.log(), ActionEntry.class)).noneMatch(e -> e.actionInProgress().type().equals("decay"));
    }

    private static Draw.Gaussian varied(double value) {
        return new Draw.Gaussian(value, 0.05 * value, new Draw.Truncate(Double.MIN_VALUE, 2 * value), value);
    }
}
