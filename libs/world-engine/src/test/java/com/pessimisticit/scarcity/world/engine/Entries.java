package com.pessimisticit.scarcity.world.engine;

import java.util.List;

/** Picking log entries of one class out of an advance's log, in tests. */
final class Entries {

    private Entries() {
    }

    /** The entries of {@code type}, in log order. */
    static <T extends LogEntry> List<T> of(List<LogEntry> log, Class<T> type) {
        return log.stream().filter(type::isInstance).map(type::cast).toList();
    }

    /** The entries of {@code type} about {@code resource}, in log order. */
    static <T extends LogEntry> List<T> of(List<LogEntry> log, Class<T> type, String resource) {
        return of(log, type).stream().filter(logEntry -> resource.equals(logEntry.resource())).toList();
    }

    /** The effects of {@code effectType}, in log order. */
    static List<EffectEntry> effects(List<LogEntry> log, String effectType) {
        return of(log, EffectEntry.class).stream()
                .filter(effectEntry -> effectEntry.loggedEffect().type().equals(effectType))
                .toList();
    }

    /** {@code entry} as a {@code type}; fails when it is another kind. */
    static <T extends LogEntry> T as(LogEntry entry, Class<T> type) {
        if (!type.isInstance(entry)) {
            throw new AssertionError(
                    "entry " + entry.seq() + " is a " + entry.kind().wire() + ", not a " + type.getSimpleName());
        }
        return type.cast(entry);
    }
}
