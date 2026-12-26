package com.pessimisticit.scarcity.world.seed;

/** A run of fixed entity ids, from the one whose last group is {@code first}. */
public record IdBlock(int first) {

    /** The id at {@code index} in the run. */
    public String id(int index) {
        return String.format("entity:00000000-0000-4000-8000-%012x", first + index);
    }
}
