package com.pessimisticit.scarcity.world.db;

import java.util.Set;

/** The cells each mob of an area has seen, as stored. */
@FunctionalInterface
public interface SeenCells {

    /** The ids of the cells {@code mob} has seen. */
    Set<String> by(String mob);
}
