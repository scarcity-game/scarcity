package com.pessimisticit.scarcity.world.model;

import java.util.Locale;

/** An enum whose constants are written in lower case in JSON, metrics and messages. */
public interface WireNamed {

    /** The constant's name in Java ({@link Enum#name}). */
    String name();

    default String wireName() {
        return name().toLowerCase(Locale.ROOT);
    }
}
