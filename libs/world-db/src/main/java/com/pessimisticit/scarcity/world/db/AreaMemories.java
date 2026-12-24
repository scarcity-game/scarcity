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
 * {@link Memory}, and the cells it has seen. The cells of a mob are read when it first has a turn: most mobs of an area
 * have none in an advance. Not thread-safe.
 */
public final class AreaMemories {

    private final Map<String, Memory> byMob;
    private final SeenCells stored;
    private final Map<String, Set<String>> seen;
    private final Map<String, Memory> changed;
    private final Map<String, Set<String>> newlySeen;

    /** @param stored where the cells a mob has seen are read from, in the transaction the memories were loaded in */
    public AreaMemories(Map<String, Memory> byMob, SeenCells stored) {
        this.byMob = new HashMap<>(byMob);
        this.stored = stored;
        this.seen = new HashMap<>();
        this.changed = new TreeMap<>();
        this.newlySeen = new TreeMap<>();
    }

    /** Nothing remembered, and nothing seen. */
    public static AreaMemories none() {
        return new AreaMemories(Map.of(), _ -> Set.of());
    }

    /** What {@code mob} remembers; {@link Memory#NONE} for one that has no memory yet. */
    public Memory of(String mob) {
        return byMob.getOrDefault(mob, Memory.NONE);
    }

    /** Whether {@code mob} has seen the cell {@code cellId} before. */
    public boolean knows(String mob, String cellId) {
        return seen(mob).contains(cellId);
    }

    /** The mob whose turn {@code request} is has it from now on: its memory, and the cells it was sent, as seen. */
    public void learn(TurnRequest request) {
        String mob = request.entity();
        if (!request.memory().equals(of(mob))) {
            byMob.put(mob, request.memory());
            changed.put(mob, request.memory());
        }
        request.cells().stream().map(Cell::id).filter(seen(mob)::add)
                .forEach(cellId -> newlySeen.computeIfAbsent(mob, _ -> new TreeSet<>()).add(cellId));
    }

    private Set<String> seen(String mob) {
        return seen.computeIfAbsent(mob, id -> new HashSet<>(stored.by(id)));
    }

    Map<String, Memory> changed() {
        return Collections.unmodifiableMap(changed);
    }

    Map<String, Set<String>> newlySeen() {
        return Collections.unmodifiableMap(newlySeen);
    }
}
