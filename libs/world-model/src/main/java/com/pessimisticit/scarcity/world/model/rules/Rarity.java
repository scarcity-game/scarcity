package com.pessimisticit.scarcity.world.model.rules;

/** How much a mob belongs in a {@link DungeonBranch}, not how dangerous it is. The declaration order is the draw's. */
public enum Rarity {
    COMMON(10.0),
    UNCOMMON(2.5),
    RARE(0.5);

    private final double weight;

    Rarity(double weight) {
        this.weight = weight;
    }

    /** What a species of this rarity weighs in the draw of a mob, on its home floor. */
    public double weight() {
        return weight;
    }
}
