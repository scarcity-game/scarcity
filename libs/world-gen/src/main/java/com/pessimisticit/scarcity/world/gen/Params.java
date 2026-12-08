package com.pessimisticit.scarcity.world.gen;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * The parameters a generator logs from {@code params()}, in the order they are put: a map built
 * one key at a time, so each generator says what it has without its own map.
 */
final class Params {

    private final Map<String, Object> values;

    private Params() {
        values = new LinkedHashMap<>();
    }

    /** An empty set of parameters, to be filled with {@link #put}. */
    static Params start() {
        return new Params();
    }

    Params put(String key, Object value) {
        values.put(key, value);
        return this;
    }

    Map<String, Object> toMap() {
        return values;
    }
}
