package com.pessimisticit.scarcity.world.engine;

import com.pessimisticit.scarcity.world.model.WorldJson;
import com.pessimisticit.scarcity.world.model.rules.Applied;
import com.pessimisticit.scarcity.world.model.rules.LogTag;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.JsonNodeFactory;
import tools.jackson.databind.node.ObjectNode;

/**
 * One area log entry (docs/log.md): one subclass per {@link Kind}, each made with exactly what its kind carries and
 * writing its own body. What the caller stores as columns ({@code seq}, {@code time}, {@code kind}, {@code cause},
 * {@code root}, {@code resource}) is read from here; {@link #bodyJson()} is the rest, in the contract's shape. The
 * caller adds {@code area} and {@code wallTime}. {@link #logTag()} is how the entry reads among the player's
 * messages (docs/log.md, "Messages"), in the body as {@code category}, {@code type} and {@code level}.
 */
public abstract class LogEntry {

    /** {@code kind}: its name in the log, and whether it counts as an event in the advance's metrics. */
    public enum Kind {
        SNAPSHOT("snapshot", false), INTENT("intent", false), EFFECT("effect", false),
        ACTION_CANCELLED("action-cancelled", false), ACTION_START("action-start", true),
        ACTION_PROGRESS("action-progress", false), ACTION_END("action-end", true),
        ACTION_INTERRUPTED("action-interrupted", true), CONTACT("contact", false), QUEUE("queue", false),
        CATCH_UP("catch-up", false);

        private final String wire;
        private final boolean event;

        Kind(String wire, boolean event) {
            this.wire = wire;
            this.event = event;
        }

        public String wire() {
            return wire;
        }

        /** An action starting, ending or interrupted. */
        public boolean event() {
            return event;
        }
    }

    /** Where an entry sits: its seq, game time, cause (null: none) and root. */
    record Head(long seq, double time, Long cause, long root) {
    }

    private final Head head;
    private final LogTag logTag;

    LogEntry(Head head, LogTag logTag) {
        this.head = Objects.requireNonNull(head, "head");
        this.logTag = Objects.requireNonNull(logTag, "logTag");
    }

    public abstract Kind kind();

    public long seq() {
        return head.seq();
    }

    public double time() {
        return head.time();
    }

    /** The seq of the entry that caused this one, or null. */
    public Long cause() {
        return head.cause();
    }

    public long root() {
        return head.root();
    }

    public LogTag logTag() {
        return logTag;
    }

    final Head head() {
        return head;
    }

    /** The resource the entry is about, or null. */
    public String resource() {
        return null;
    }

    /** The ids of those the entry is about: whose it is, or whom it names or acts upon. */
    Set<String> about() {
        return resource() == null ? Set.of() : Set.of(resource());
    }

    /** Every text in {@code node}, the ids among them. */
    static Set<String> texts(JsonNode node) {
        Set<String> texts = new HashSet<>();
        if (node.isString()) {
            texts.add(node.asString());
        }
        node.values().forEach(inside -> texts.addAll(texts(inside)));
        return texts;
    }

    /** The draws behind the entry: only an {@code effect}'s strike draws ({@code hit}, {@code damage}) are logged. */
    public List<LoggedDraw> draws() {
        return List.of();
    }

    public List<LogChange> changes() {
        return List.of();
    }

    /** This entry with every change that has no version yet given {@code version.apply(id)}. */
    LogEntry withVersions(Function<String, Long> version) {
        return this;
    }

    /** Everything but the columns, in the shape of docs/log.md. */
    public final ObjectNode bodyJson() {
        ObjectNode node = JsonNodeFactory.instance.objectNode();
        node.put("category", logTag.type().category().wire());
        node.put("type", logTag.type().wire());
        node.put("level", logTag.level());
        writeBody(node);
        ArrayNode drawsNode = node.putArray("draws");
        draws().forEach(d -> drawsNode.add(d.toJson()));
        ArrayNode changesNode = node.putArray("changes");
        changes().forEach(c -> changesNode.add(c.toJson()));
        writeAfterChanges(node);
        return node;
    }

    /** Two entries are equal when they are of one kind, sit at one place in the log and have the same body: a replay writes equal entries. */
    @Override
    public final boolean equals(Object o) {
        return o instanceof LogEntry other && getClass() == other.getClass() && head.equals(other.head)
                && Objects.equals(resource(), other.resource()) && bodyJson().equals(other.bodyJson());
    }

    @Override
    public final int hashCode() {
        return Objects.hash(getClass(), head, resource(), bodyJson());
    }

    @Override
    public String toString() {
        return kind().wire() + " " + head + " " + (resource() == null ? "" : resource() + " ") + bodyJson();
    }

    /** This kind's own keys, which come before {@code draws} and {@code changes}. */
    abstract void writeBody(ObjectNode node);

    /** This kind's keys that come after {@code changes}; none by default. */
    void writeAfterChanges(ObjectNode node) {
    }

    static void putRecord(ObjectNode node, String key, Object value) {
        if (value != null) {
            node.set(key, WorldJson.toObject(value));
        }
    }

    static void putJson(ObjectNode node, String key, ObjectNode value) {
        if (value != null) {
            node.set(key, value.deepCopy());
        }
    }

    static ObjectNode copy(ObjectNode value) {
        return value == null ? null : value.deepCopy();
    }

    /** {@code changes} with every change that has no version yet given {@code version.apply(id)}. */
    static List<LogChange> resolve(List<LogChange> changes, Function<String, Long> version) {
        return changes.stream()
                .map(c -> c.version() == null && c.op() != LogChange.Op.DESTROYED ? c.withVersion(version.apply(c.id())) : c)
                .toList();
    }

    /** An {@link Applied}'s result as an entry carries it, or null when it has none. */
    static ObjectNode json(Applied applied) {
        return applied.result() == null ? null : WorldJson.toObject(applied.result());
    }
}
