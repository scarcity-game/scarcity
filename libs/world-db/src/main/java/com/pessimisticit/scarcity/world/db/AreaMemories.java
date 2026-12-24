package com.pessimisticit.scarcity.world.db;

import com.pessimisticit.scarcity.world.model.Memory;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.TreeMap;

/** The memories of one area's mobs, as loaded and then changed by one advance ({@link MobMemories}). Not thread-safe. */
public final class AreaMemories {

    private final Map<String, Memory> byMob;
    private final Map<String, Memory> changed;

    public AreaMemories(Map<String, Memory> byMob) {
        this.byMob = new HashMap<>(byMob);
        this.changed = new TreeMap<>();
    }

    /** What {@code mob} remembers; {@link Memory#NONE} for one that has no memory yet. */
    public Memory of(String mob) {
        return byMob.getOrDefault(mob, Memory.NONE);
    }

    /** {@code mob} remembers this from now on. */
    public void put(String mob, Memory memory) {
        if (!memory.equals(of(mob))) {
            byMob.put(mob, memory);
            changed.put(mob, memory);
        }
    }

    Map<String, Memory> changed() {
        return Collections.unmodifiableMap(changed);
    }
}
