package com.pessimisticit.scarcity.world.db;

import com.pessimisticit.scarcity.world.model.Cell;
import com.pessimisticit.scarcity.world.model.Memory;
import com.pessimisticit.scarcity.world.model.TurnRequest;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

/**
 * What one area's mobs remember, as loaded and then changed by one advance ({@link MobMemories}): each one's
 * {@link Memory}, and the cells seen by each that is away from home. Not thread-safe.
 */
public final class AreaMemories {

    private final Map<String, Memory> byMob;
    private final Map<String, Set<String>> seenByVisitor;
    private final Map<String, Memory> changed;
    private final Map<String, Set<String>> newlySeen;

    /** @param seenByVisitor the cells each mob that is away from home has seen here; every other mob is at home */
    public AreaMemories(Map<String, Memory> byMob, Map<String, Set<String>> seenByVisitor) {
        this.byMob = new HashMap<>(byMob);
        this.seenByVisitor = new HashMap<>();
        seenByVisitor.forEach((mob, cells) -> this.seenByVisitor.put(mob, new HashSet<>(cells)));
        this.changed = new TreeMap<>();
        this.newlySeen = new TreeMap<>();
    }

    /** Nothing remembered, and every mob at home. */
    public static AreaMemories none() {
        return new AreaMemories(Map.of(), Map.of());
    }

    /** What {@code mob} remembers; {@link Memory#NONE} for one that has no memory yet. */
    public Memory of(String mob) {
        return byMob.getOrDefault(mob, Memory.NONE);
    }

    /** Whether {@code mob} knows the cell {@code cellId} without seeing it now: it is at home, or it has seen it. */
    public boolean knows(String mob, String cellId) {
        Set<String> seen = seenByVisitor.get(mob);
        return seen == null || seen.contains(cellId);
    }

    /** The mob whose turn {@code request} is has it from now on: its memory, and, away from home, its cells as seen. */
    public void learn(TurnRequest request) {
        String mob = request.entity();
        if (!request.memory().equals(of(mob))) {
            byMob.put(mob, request.memory());
            changed.put(mob, request.memory());
        }
        Set<String> seen = seenByVisitor.get(mob);
        if (seen != null) {
            request.cells().stream().map(Cell::id).filter(seen::add)
                    .forEach(cellId -> newlySeen.computeIfAbsent(mob, _ -> new TreeSet<>()).add(cellId));
        }
    }

    Map<String, Memory> changed() {
        return Collections.unmodifiableMap(changed);
    }

    Map<String, Set<String>> newlySeen() {
        return Collections.unmodifiableMap(newlySeen);
    }
}
