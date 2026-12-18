package com.pessimisticit.scarcity.world.model;

import java.util.Optional;

/**
 * How well a weapon or a piece of armour was made (docs/resources.md, "Quality"). An item prototype with a
 * quality is its plain prototype's name behind the quality's: {@code fine-longsword} is a {@code longsword}
 * made with the {@link #FINE} factors ({@link ItemPrototypes}, {@link Item#withQuality}). A plain prototype is
 * the common quality, with no name of its own: every factor 1.
 */
public enum Quality {
    CRUDE("crude", 0.85, 0.9, 0.8, 1.15),
    FINE("fine", 1.1, 1.05, 1.15, 0.95),
    MASTERWORK("masterwork", 1.25, 1.1, 1.3, 0.9);

    private final String label;
    private final double damage;
    private final double accuracy;
    private final double protection;
    private final double mass;

    /**
     * @param damage     multiplies a weapon's {@code damage}
     * @param accuracy   multiplies a weapon's {@code accuracy}, and a shield's {@code evasion} (how well it handles)
     * @param protection multiplies each type of an armour's {@code protection}
     * @param mass       multiplies the item's {@code mass} (poor work is clumsy and thick, good work is balanced and thin)
     */
    Quality(String label, double damage, double accuracy, double protection, double mass) {
        this.label = label;
        this.damage = damage;
        this.accuracy = accuracy;
        this.protection = protection;
        this.mass = mass;
    }

    /** The word before the item's name and prototype: {@code crude}, {@code fine}, {@code masterwork}. */
    public String label() {
        return label;
    }

    public double damage() {
        return damage;
    }

    public double accuracy() {
        return accuracy;
    }

    public double protection() {
        return protection;
    }

    public double mass() {
        return mass;
    }

    /** The quality {@code prototype} names (its first word), when it names one. */
    public static Optional<Quality> of(String prototype) {
        for (Quality quality : values()) {
            if (prototype.startsWith(quality.label + "-")) {
                return Optional.of(quality);
            }
        }
        return Optional.empty();
    }

    /** The plain prototype {@code prototype} is made from: itself when it names no quality. */
    public static String baseOf(String prototype) {
        return of(prototype).map(quality -> prototype.substring(quality.label.length() + 1)).orElse(prototype);
    }

    /** The prototype of {@code base} made with this quality. */
    public String prototypeOf(String base) {
        return label + "-" + base;
    }
}
