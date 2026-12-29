package com.pessimisticit.scarcity.world.model.rules;

/**
 * How much a mob or an item belongs in a {@link DungeonBranch}, not how dangerous or good it is. The declaration order
 * is the draw's.
 */
public enum Rarity {
    COMMON(10.0),
    UNCOMMON(2.5),
    RARE(0.5),
    /** Not of the place at all: what may turn up in a themed branch from elsewhere. */
    STRAY(0.15);

    private final double weight;

    Rarity(double weight) {
        this.weight = weight;
    }

    /** What a species or an item of this rarity weighs in the draw of a mob or a find, on its home floor. */
    public double weight() {
        return weight;
    }
}
