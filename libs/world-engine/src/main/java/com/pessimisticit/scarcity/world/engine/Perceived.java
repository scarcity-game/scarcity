package com.pessimisticit.scarcity.world.engine;

import java.util.List;
import java.util.Set;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

/**
 * A log entry, and what of it a character perceived (docs/log.md, "What a player reads").
 *
 * @param changes what it changed in the character's view
 * @param inSight those the entry is about that were in sight before it or after it
 * @param after those that are after it
 */
record Perceived(LogEntry entry, List<LogChange> changes, Set<String> inSight, Set<String> after) {

    /** Whether the player is told of it. A contact says where both are, so both have to be in sight. */
    boolean kept() {
        if (!changes.isEmpty() || entry instanceof QueueEntry) {
            return true;
        }
        return entry instanceof ContactEntry ? inSight.containsAll(entry.about()) : !inSight.isEmpty();
    }

    /** The entry as the player reads it, its changes at the versions they have in {@code view}. */
    SeenEntry entry(SeenArea view) {
        ObjectNode body = entry.bodyJson();
        ArrayNode seen = body.putArray("changes");
        changes.forEach(change -> seen.add(versioned(change, view).toJson()));
        if (entry instanceof ActionEntry && !after.contains(entry.resource())) {
            // It went out of sight: how far it got is not seen.
            body.remove("result");
        }
        if (body.get("actedUpon") instanceof ArrayNode acted) {
            acted.removeIf(one -> !inSight.contains(one.path("resource").asString()));
        }
        return new SeenEntry(entry.seq(), body);
    }

    private static LogChange versioned(LogChange change, SeenArea view) {
        Seen seen = view.things().get(change.id());
        return seen == null ? change : change.withVersion(seen.resource().version());
    }
}
