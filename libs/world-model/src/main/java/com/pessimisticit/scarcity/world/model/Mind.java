package com.pessimisticit.scarcity.world.model;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import java.nio.charset.StandardCharsets;
import java.util.Optional;
import tools.jackson.databind.node.ObjectNode;

/**
 * What an intelligence keeps in mind for a mob from one turn to the next (docs/actions.md, "Memory"): any JSON object
 * of at most {@link #MAX_BYTES}. Only the intelligence that wrote it knows what it means; world stores it and sends it
 * back.
 */
public record Mind(@JsonValue ObjectNode value) {

    /** The most bytes of JSON it may be: a mode, since when and a goal, not a map. */
    public static final int MAX_BYTES = 1024;

    @JsonCreator(mode = JsonCreator.Mode.DELEGATING)
    public Mind {
        value = Check.required(value, "mind").deepCopy();
        int bytes = value.toString().getBytes(StandardCharsets.UTF_8).length;
        if (bytes > MAX_BYTES) {
            throw new IllegalArgumentException("mind: must be at most " + MAX_BYTES + " bytes of JSON, got " + bytes);
        }
    }

    /** {@code record} as a mind. */
    public static Mind of(Record record) {
        return new Mind(WorldJson.toObject(record));
    }

    /** A copy: an {@code ObjectNode} is mutable, and the record must stay immutable. */
    @Override
    public ObjectNode value() {
        return value.deepCopy();
    }

    /** It read as a {@code type}; empty if it isn't one, as after its intelligence changed what it keeps. */
    public <T extends Record> Optional<T> read(Class<T> type) {
        try {
            return Optional.of(WorldJson.fromJson(value, type));
        } catch (WorldJsonException e) {
            return Optional.empty();
        }
    }
}
