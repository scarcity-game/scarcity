package com.pessimisticit.scarcity.world.engine;

import com.pessimisticit.scarcity.world.model.Turn;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Whose turn it is in an area (docs/actions.md, "Turns"). */
final class TurnQueue {

    private final AreaRun areaRun;
    /** When each idle entity became idle: the turns it began with, then every action's end. */
    private final Map<String, Double> idleSince;

    TurnQueue(AreaRun areaRun, List<Turn> turns) {
        this.areaRun = areaRun;
        this.idleSince = new HashMap<>();
        turns.forEach(turn -> idleSince.put(turn.entity(), turn.since()));
    }

    /** {@code id} started an action. */
    void busy(String id) {
        idleSince.remove(id);
    }

    /** {@code id} has been idle since {@code time}, or since it already was. */
    void idle(String id, double time) {
        idleSince.putIfAbsent(id, time);
    }

    /**
     * The controlled idle entities, by {@code since} then id: the first is up. One with no known start (created idle)
     * is queued from now. An area with no player, npc or arrival gives no turns.
     */
    List<Turn> queue() {
        if (!areaRun.occupied(areaRun.time())) {
            return List.of();
        }
        return areaRun.entities().entrySet().stream()
                .filter(entry -> entry.getValue().controller() != null && entry.getValue().idle())
                .map(entry -> new Turn(entry.getKey(), entry.getValue().controller(),
                        idleSince.getOrDefault(entry.getKey(), areaRun.time())))
                .sorted(Comparator.comparingDouble(Turn::since).thenComparing(Turn::entity))
                .toList();
    }
}
