package com.pessimisticit.scarcity.world.engine;

import static com.pessimisticit.scarcity.world.engine.Room.HERMIT;
import static com.pessimisticit.scarcity.world.engine.Room.PILLAR;
import static com.pessimisticit.scarcity.world.engine.Room.RAT;
import static org.assertj.core.api.Assertions.assertThat;

import com.pessimisticit.scarcity.combat.Combat;
import com.pessimisticit.scarcity.combat.LineAttack;
import com.pessimisticit.scarcity.combat.MeleeAttack;
import com.pessimisticit.scarcity.world.model.ActionInProgress;
import com.pessimisticit.scarcity.world.model.Timing;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** Entry bodies in the shape of docs/log.md, and the snapshot entry. */
class LogEntryTest {

    private static Store example() {
        return new Store(Room.area(10.0))
                .put(PILLAR, Room.pillar())
                .put(HERMIT, Room.hermit())
                .put(RAT, Room.rat(Room.repeatWait(1.0)).withAction(new ActionInProgress("wait",
                        Room.object("{\"duration\":1.0}"), 10.0, 11.0, Timing.NONE, 15L)))
                .logFrom(20, Map.of(15L, 15L));
    }

    @Test
    void anIntentCarriesWhoWhatAndTheReportedPickVerbatim() {
        Intent intent = new Intent(HERMIT, Room.waitFor(2.0), Room.SERVICE, null,
                Room.object("{\"draw\":{\"u\":0.42},\"note\":\"not checked\"}"));
        AdvanceResult advanceResult = new Engine(Combat.standard())
                .advance(example().snapshot(), intent, new ScriptedRandom(), 20);

        assertThat(advanceResult.log().getFirst().bodyJson()).isEqualTo(Room.object("""
                {"category":"game","type":"intent","level":4,
                 "controller":{"kind":"service","principal":"hermit"},
                 "actionSpec":{"type":"wait","params":{"duration":2.0}},
                 "reported":{"draw":{"u":0.42},"note":"not checked"},
                 "draws":[],"changes":[]}"""));
    }

    @Test
    void everyEntryOfAThrowHasItsRulesTag() {
        AdvanceResult advanceResult = new Engine(Combat.standard()).advance(Room.armed(example()).snapshot(),
                Room.intent(Room.throwPebble()), new ScriptedRandom().normal(0.0, 0.4).uniform(0.9, 0.1), 20);

        assertThat(advanceResult.log())
                .extracting(logEntry -> logEntry.kind().wire() + " " + logEntry.logTag().type().wireName()
                        + " " + logEntry.logTag().level())
                .containsExactly(
                        "intent intent 4",
                        "action-start attack 5", // the throw
                        "effect attack 5", // line-attack
                        "effect skill 4", // discover-skill: throwing, by the hermit
                        "effect damage 5", // to the pillar, by the hermit: no user plays either
                        "effect event 2", // break
                        "effect event 2", // settle
                        "effect event 2", // create-item (the rubble)
                        "effect noise 2", // where it landed
                        "action-end wait 1", // the rat
                        "action-start wait 1",
                        "action-end attack 1", // the throw's recovery
                        "action-end wait 1",
                        "action-start wait 1");
    }

    /** A 30 g pebble from a thrower with no attributes; every hit on what stands still crushes. The draw's z is 0.4. */
    private static final double MEAN =
            MeleeAttack.CRUSHING_DAMAGE * LineAttack.THROWN_DAMAGE * Math.sqrt(0.03);
    private static final double SD = MeleeAttack.DAMAGE_SD * MEAN;
    private static final double DAMAGE = MEAN + 0.4 * SD;

    @Test
    void effectAndActionBodiesHaveTheirDrawsResultsAndChanges() {
        AdvanceResult advanceResult = new Engine(Combat.standard()).advance(Room.armed(example()).snapshot(),
                Room.intent(Room.throwPebble()), new ScriptedRandom().normal(0.0, 0.4).uniform(0.9, 0.1), 20);

        LogEntry damage = advanceResult.log().get(4);
        assertThat(Room.object(damage.bodyJson().toString())).isEqualTo(Room.object("""
                {"category":"game","type":"damage","level":5,
                 "loggedEffect":{"type":"damage","params":{"target":"%s","from":{"x":8.0,"y":4.0},"mode":%s,"left":%s,
                 "right":%s,"min":0.0,"max":%s,
                 "damageTypes":{"slashing":0.0,"piercing":0.0,"bludgeoning":1.0}}},
                 "result":{"hpBefore":100.0,"hpAfter":%s,"taken":%s,"types":{
                   "slashing":{"damage":0.0,"armour":0.0,"divisor":1.0,"taken":0.0},
                   "piercing":{"damage":0.0,"armour":0.0,"divisor":1.0,"taken":0.0},
                   "bludgeoning":{"damage":%s,"armour":0.0,"divisor":1.0,"taken":%s}}},
                 "draws":[{"for":"damage","dist":"split-gaussian","mode":%s,"left":%s,"right":%s,
                           "truncate":{"min":0.0,"max":%s},
                           "value":%s}],
                 "changes":[{"id":"%s","type":"entity","op":"changed","version":2,
                            "state":{"resourceKind":"entity","entityKind":"fixed","prototype":"pillar","id":"%s",
                                     "version":2,"name":"pillar",
                                      "position":{"x":5.0,"y":4.0},"radius":0.5,
                                     "hp":%s,"foes":["%s"],"overlap":false,"damageable":true}}]}"""
                .formatted(PILLAR, MEAN, SD, SD, Double.MAX_VALUE, 100.0 - DAMAGE, DAMAGE, DAMAGE, DAMAGE, MEAN, SD, SD,
                        Double.MAX_VALUE, DAMAGE, PILLAR, PILLAR, 100.0 - DAMAGE, HERMIT)));
        LogEntry throwStart = advanceResult.log().get(1);
        assertThat(throwStart.bodyJson().get("actionInProgress").get("seq").asLong()).isEqualTo(21);
        assertThat(throwStart.bodyJson().has("result")).isFalse();
    }

    @Test
    void aSnapshotListsTheAreaAndEveryEntityWithItsVersion() {
        AreaSnapshot snapshot = example().snapshot();
        LogEntry entry = new SnapshotEntry(19, snapshot);

        assertThat(entry.kind()).isEqualTo(LogEntry.Kind.SNAPSHOT);
        assertThat(entry.root()).isEqualTo(19);
        assertThat(entry.cause()).isNull();
        assertThat(entry.time()).isEqualTo(10.0);
        assertThat(entry.changes()).extracting(LogChange::id).containsExactly(Room.AREA, PILLAR, HERMIT, RAT);
        assertThat(entry.changes()).allMatch(change -> change.op() == LogChange.Op.SNAPSHOT);
        assertThat(entry.changes().getFirst().version()).isEqualTo(5L);
        assertThat(entry.bodyJson().get("changes").get(0).get("state").get("time").asDouble()).isEqualTo(10.0);
    }
}
