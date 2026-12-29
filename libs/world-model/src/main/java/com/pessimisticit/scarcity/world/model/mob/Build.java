package com.pessimisticit.scarcity.world.model.mob;

import com.pessimisticit.scarcity.world.model.Creature;

/**
 * How big a mob is for its species (docs/creatures.md, "Variants"): at the same level a huge one has more hp and
 * reach and is slower and clumsier, a tiny one the other way round. Everything follows from its size.
 */
public enum Build {
    USUAL("", 1.0, 0.9),
    HUGE("huge", 1.25, 0.05),
    TINY("tiny", 0.75, 0.05);

    private static final double HP = 1.2;
    private static final double SPEED = -0.6;
    private static final double DEXTERITY = -1.3;
    private static final double STRIKE_TIME = 0.4;

    private final String word;
    private final double size;
    private final double chance;

    /**
     * @param word what its name says of it; empty for nothing
     * @param size its radius over its species'
     * @param chance how many of the mobs drawn are of it
     */
    Build(String word, double size, double chance) {
        this.word = word;
        this.size = size;
        this.chance = chance;
    }

    public String word() {
        return word;
    }

    /** Its radius over its species'. */
    public double size() {
        return size;
    }

    /** How many of the mobs drawn are of it, as a share. */
    public double chance() {
        return chance;
    }

    /** {@code species}, a whole one, of this build. */
    Species applied(Species species) {
        if (size == 1.0) {
            return species;
        }
        double hp = species.maxHp() * power(HP);
        Creature sized = (Creature) species.withRadius(size * species.radius())
                .withMass(power(3) * species.mass())
                .withSpeed(power(SPEED) * species.speed())
                .withHp(hp).withMaxHp(hp).withHpPerLevel(power(HP) * species.hpPerLevel())
                .withAttributes(species.attributes().withDexterity(
                        power(DEXTERITY) * species.attributes().dexterity()));
        return (Species) sized.withNaturalWeapon(sized.naturalWeapon().sized(size, power(STRIKE_TIME)));
    }

    private double power(double exponent) {
        return Math.pow(size, exponent);
    }
}
