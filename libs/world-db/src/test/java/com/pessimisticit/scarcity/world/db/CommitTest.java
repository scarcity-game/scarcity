package com.pessimisticit.scarcity.world.db;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.pessimisticit.scarcity.combat.Combat;
import com.pessimisticit.scarcity.resourcemodel.ChangeBatch;
import com.pessimisticit.scarcity.resourcemodel.ChangeBatch.Change;
import com.pessimisticit.scarcity.world.engine.AdvanceResult;
import com.pessimisticit.scarcity.world.engine.AreaSnapshot;
import com.pessimisticit.scarcity.world.engine.Engine;
import com.pessimisticit.scarcity.world.engine.LogEntry;
import com.pessimisticit.scarcity.world.engine.Write;
import com.pessimisticit.scarcity.world.model.Item;
import com.pessimisticit.scarcity.world.model.Resource;
import com.pessimisticit.scarcity.world.model.ResourceKind;
import com.pessimisticit.scarcity.world.model.WorldJson;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.StreamSupport;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ObjectNode;

/** {@link AreaRepository#commit} of real engine results: what lands in the tables and on the channel. */
class CommitTest extends DbTest {

    private final Room room;

    CommitTest() throws Exception {
        this.room = new Room(resourceStore, tx);
        listenTo(room.area);
    }

    private long areaVersion() {
        return resourceStore.get(room.area).orElseThrow().version();
    }

    private List<JsonNode> log() {
        return toList(areaLogReader.read(room.area, 0, AreaLogReader.MAX_LIMIT, null).get("entries"));
    }

    private static List<JsonNode> toList(JsonNode array) {
        return StreamSupport.stream(array.spliterator(), false).toList();
    }

    private List<String> sorted(String... ids) {
        return List.of(ids).stream().sorted().toList();
    }

    private static List<String> concat(String first, List<String> middle, String... last) {
        List<String> out = new ArrayList<>();
        out.add(first);
        out.addAll(middle);
        out.addAll(List.of(last));
        return out;
    }

    @Test
    void anAdvanceWritesTheAreaOnceWhateverItCreatesAndDestroys() {
        long before = areaVersion();
        AdvanceResult thrown = advance(room.area, room.throwAtPillar(), Room.hitAndBreak(), T0);
        assertThat(thrown.created()).hasSize(1);
        assertThat(areaVersion()).isEqualTo(before + 1).isEqualTo(thrown.areaVersion());

        AdvanceResult waited = advance(room.area, room.waitFor(1.0), new ScriptedRandom(), T0);
        assertThat(waited.created()).isEmpty();
        assertThat(waited.destroyed()).isEmpty();
        assertThat(areaVersion()).isEqualTo(before + 2);
    }

    @Test
    void theBatchIsTheAreaThenChangedThenCreatedThenItemsChainedByLogSeq() throws Exception {
        long headBefore = areaLogReader.read(room.area, 0, 1, null).path("last").asLong(0);
        AdvanceResult thrown = advance(room.area, room.throwAtPillar(), Room.hitAndBreak(), T0);
        AdvanceResult again = advance(room.area, room.throwAtPillar(), Room.hitAndBreak(), T0);
        List<ChangeBatch> batches = batches(room.area, 2);

        assertThat(batches).hasSize(2);
        String stash = thrown.created().getFirst();
        String rubble = thrown.writes().stream().filter(write -> write.item() && !write.id().equals(room.pebbles))
                .findFirst().orElseThrow().id();
        ChangeBatch first = batches.get(0);
        assertThat(first.traceparent()).isEqualTo(TRACEPARENT);
        assertThat(first.fromLogSeq()).isEqualTo(headBefore);
        assertThat(first.logSeq()).isEqualTo(thrown.lastSeq());
        assertThat(ids(first)).isEqualTo(concat(room.area, sorted(room.orbiter, room.pillar, room.rat), stash,
                room.pebbles, rubble));
        Change area = first.changes().getFirst();
        assertThat(area.kind()).isEqualTo(Change.Kind.UPDATE);
        assertThat(area.childrenAdded()).containsExactly(stash);
        assertThat(area.childrenRemoved()).isEmpty();
        assertThat(area.set().has("time")).isTrue();
        assertThat(first.changes().get(4).kind()).isEqualTo(Change.Kind.CREATED);
        assertThat(first.changes().get(4).version()).as("made, then its item: one bump").isEqualTo(2);
        assertThat(change(first, room.pebbles).kind()).as("one pebble fewer").isEqualTo(Change.Kind.UPDATE);
        assertThat(change(first, rubble).kind()).isEqualTo(Change.Kind.CREATED);
        assertThat(change(first, rubble).version()).isEqualTo(1);
        for (Change c : first.changes().subList(1, 4)) {
            assertThat(c.kind()).isEqualTo(Change.Kind.UPDATE);
            assertThat(c.version()).isEqualTo(thrown.write(c.id()).orElseThrow().version());
        }
        assertThat(resourceStore.get(stash).orElseThrow().version())
                .as("made, its item, then its mass grown")
                .isEqualTo(3);
        assertThat(resourceStore.get(stash).orElseThrow().children()).containsExactly(rubble);
        assertThat(resourceStore.areaOf(rubble)).contains(room.area);

        ChangeBatch second = batches.get(1);
        assertThat(second.fromLogSeq()).isEqualTo(first.logSeq());
        assertThat(second.logSeq()).isEqualTo(again.lastSeq())
                .isEqualTo(areaLogReader.read(room.area, 0, 1, null).get("last").asLong());
        assertThat(ids(second)).as("the rubble stacks: the stash's mass grows")
                .isEqualTo(concat(room.area, sorted(room.orbiter, room.pillar, room.rat, stash),
                        sorted(room.pebbles, rubble).toArray(String[]::new)));
        assertThat(change(second, rubble).kind()).isEqualTo(Change.Kind.UPDATE);
        assertThat(change(second, rubble).version()).isEqualTo(2);
        assertThat(((Item) resourceStore.get(rubble).orElseThrow()).mass()).isEqualTo(60.0);
    }

    private static Change change(ChangeBatch batch, String id) {
        return batch.changes().stream().filter(change -> change.id().equals(id)).findFirst().orElseThrow();
    }

    private static List<String> ids(ChangeBatch batch) {
        return batch.changes().stream().map(Change::id).toList();
    }

    @Test
    void eachUpdateAppliedToWhatTheStoreHeldGivesWhatItHoldsNow() throws Exception {
        Map<String, ObjectNode> before = new HashMap<>();
        for (String id : List.of(room.area, room.orbiter, room.pillar, room.rat, room.pebbles)) {
            before.put(id, (ObjectNode) WorldJson.MODEL.toTree(resourceStore.get(id).orElseThrow()));
        }
        advance(room.area, room.throwAtPillar(), Room.hitAndBreak(), T0);
        for (Change c : batches(room.area, 1).getFirst().changes()) {
            Resource stored = resourceStore.get(c.id()).orElseThrow();
            assertThat(c.version()).as(c.id()).isEqualTo(stored.version());
            if (c.kind() == Change.Kind.UPDATE) {
                assertThat(c.applyTo(before.get(c.id())).equals(ChangeBatch.Change::compareNodes,
                        WorldJson.MODEL.toTree(stored))).as(c.id()).isTrue();
            }
        }
    }

    @Test
    void everyLoggedVersionIsTheOneTheStoreWrote() {
        AdvanceResult advanceResult = advance(room.area, room.throwAtPillar(), Room.hitAndBreak(), T0);
        for (JsonNode logEntry : log()) {
            for (JsonNode change : toList(logEntry.get("changes"))) {
                JsonNode version = change.get("version");
                if (version != null && !version.isNull() && !"snapshot".equals(change.get("op").asText())) {
                    Write write = advanceResult.write(change.get("id").asText()).orElseThrow();
                    assertThat(version.asLong())
                            .as(logEntry.get("seq") + " " + change.get("id"))
                            .isEqualTo(write.version());
                    assertThat(resourceStore.get(write.id()).orElseThrow().version()).isEqualTo(write.version());
                }
            }
        }
    }

    @Test
    void theEntriesAreStoredInTheContractShapeWithGaplessSeq() {
        AdvanceResult advanceResult = advance(room.area, room.throwAtPillar(), Room.hitAndBreak(), T0);
        List<JsonNode> logEntries = log();

        assertThat(logEntries).hasSize(advanceResult.log().size() + 1);
        for (int i = 0; i < logEntries.size(); i++) {
            assertThat(logEntries.get(i).get("seq").asLong()).isEqualTo(i + 1);
            assertThat(logEntries.get(i).get("area").asText()).isEqualTo(room.area);
            assertThat(logEntries.get(i).get("wallTime").asText()).isEqualTo(T0.toString());
        }
        JsonNode intent = logEntries.get(1);
        LogEntry engine = advanceResult.log().getFirst();
        assertThat(intent.get("kind").asText()).isEqualTo("intent");
        assertThat(intent.get("cause").isNull()).isTrue();
        assertThat(intent.get("resource").asText()).isEqualTo(room.orbiter);
        assertThat(intent.get("controller")).isEqualTo(engine.bodyJson().get("controller"));
        assertThat(intent.get("time").asDouble()).isEqualTo(engine.time());
        JsonNode effect = logEntries.stream()
                .filter(entry -> entry.get("kind").asText().equals("effect"))
                .findFirst()
                .orElseThrow();
        assertThat(effect.get("resource").isNull()).isTrue();
        assertThat(effect.get("loggedEffect").get("type").asText()).isEqualTo("line-attack");
        assertThat(effect.get("draws"))
                .singleElement()
                .satisfies(draw -> assertThat(draw.get("for").asText()).isEqualTo("hit"));
    }

    @Test
    void everyEntryNamesItsAdvanceByTheSeqOfTheAdvancesFirstEntry() {
        AdvanceResult first = advance(room.area, room.throwAtPillar(), Room.hitAndBreak(), T0);
        AdvanceResult second = advance(room.area, room.waitFor(1.0), new ScriptedRandom(), T0);
        List<JsonNode> log = log();

        long secondStart = second.log().getFirst().seq();
        assertThat(log).hasSize(first.log().size() + 1 + second.log().size());
        for (JsonNode e : log) {
            long seq = e.get("seq").asLong();
            assertThat(e.get("advance").asLong()).as("seq %d", seq).isEqualTo(seq < secondStart ? 1 : secondStart);
        }
    }

    @Test
    void aRolledBackAdvanceLeavesNoRowsNoHeadAndPublishesNothing() throws Exception {
        long before = areaVersion();
        assertThatThrownBy(() -> tx.executeWithoutResult(_ -> {
            AreaHead head = areaLock.begin(room.area, T0);
            AreaSnapshot snapshot = areaRepository.load(room.area);
            AdvanceResult advanceResult = new Engine(Combat.standard()).advance(snapshot, room.throwAtPillar(),
                    Room.hitAndBreak(), head.nextSeq());
            areaRepository.commit(head, snapshot, advanceResult, TRACEPARENT);
            throw new IllegalStateException("the caller fails after the commit");
        })).hasMessage("the caller fails after the commit");

        assertThat(areaVersion()).isEqualTo(before);
        assertThat(resourceStore.children(room.area, ResourceKind.ENTITY, 0, 10).total()).isEqualTo(3);
        assertThat(log()).isEmpty();
        assertThat(JDBC.queryForList("SELECT 1 FROM area_log_head WHERE area_id = ?", room.area)).isEmpty();

        AdvanceResult committed = advance(room.area, room.waitFor(1.0), new ScriptedRandom(), T0);
        List<ChangeBatch> batches = batches(room.area, 1);
        assertThat(batches).hasSize(1);
        assertThat(batches.getFirst().logSeq()).isEqualTo(committed.lastSeq());
        assertThat(committed.log().getFirst().seq()).isEqualTo(2);
    }

    @Test
    void aWriteWithoutTheLockFailsTheCommit() {
        assertThatThrownBy(() -> tx.executeWithoutResult(_ -> {
            AreaHead head = areaLock.begin(room.area, T0);
            AreaSnapshot snapshot = areaRepository.load(room.area);
            AdvanceResult advanceResult = new Engine(Combat.standard()).advance(snapshot, room.waitFor(1.0),
                    new ScriptedRandom(), head.nextSeq());
            resourceStore.update(resourceStore.get(room.rat).orElseThrow());
            areaRepository.commit(head, snapshot, advanceResult, TRACEPARENT);
        })).isInstanceOf(IllegalStateException.class)
                .hasMessageContaining(room.rat + ": the advance expected version 2 but the store wrote 3");
        assertThat(log()).isEmpty();
    }

    @Test
    void aResultThatDoesNotFollowTheHeadIsRefused() {
        assertThatThrownBy(() -> tx.executeWithoutResult(_ -> {
            AreaHead head = areaLock.begin(room.area, T0);
            AreaSnapshot snapshot = areaRepository.load(room.area);
            AdvanceResult advanceResult = new Engine(Combat.standard()).advance(snapshot, room.waitFor(1.0),
                    new ScriptedRandom(), head.lastSeq() + 1);
            areaRepository.commit(head, snapshot, advanceResult, TRACEPARENT);
        })).isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("the advance's log starts at 1, the head's next seq is 2");
    }
}
