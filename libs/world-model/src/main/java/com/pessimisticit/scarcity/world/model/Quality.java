package com.pessimisticit.scarcity.world.model;

import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * How well a weapon, a piece of armour or a shield was made (docs/items.md, "Quality"): an item's
 * {@code quality}, whose factors it was made with ({@code Equippable#withQuality}), and its name's first word
 * ({@code fine longsword}). An item with none is the common quality: every factor 1. A creature's {@code wearing}
 * names a quality item with its word in front ({@code fine-longsword}), so its appearance can show it.
 */
public enum Quality {
    @JsonProperty("crude") CRUDE("crude", 0.85, 0.9, 0.8, 1.15),
    @JsonProperty("fine") FINE("fine", 1.1, 1.05, 1.15, 0.95),
    @JsonProperty("masterwork") MASTERWORK("masterwork", 1.25, 1.1, 1.3, 0.9);

    private final String label;
    private final double damage;
    private final double accuracy;
    private final double protection;
    private final double mass;

    /**
     * @param damage     multiplies a weapon's {@code damage}
     * @param accuracy   multiplies a weapon's {@code accuracy}, and a shield's {@code evasion} (how well it handles)
     * @param protection multiplies each type of an armour's or a shield's {@code protection}
     * @param mass       multiplies the item's {@code mass} (poor work is clumsy and thick, good work is balanced and
     *                   thin)
     */
    Quality(String label, double damage, double accuracy, double protection, double mass) {
        this.label = label;
        this.damage = damage;
        this.accuracy = accuracy;
        this.protection = protection;
        this.mass = mass;
    }

    /**
     * The word before the item's name, and its {@code quality} on the wire: {@code crude}, {@code fine},
     * {@code masterwork}.
     */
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

    /**
     * A creature's {@code wearing} entry for an item of {@code prototype} made with {@code quality}: the quality's
     * word in front ({@code fine-longsword}); the plain prototype for the common quality (null).
     */
    public static String worn(String prototype, Quality quality) {
        return quality == null ? prototype : quality.label + "-" + prototype;
    }

    /** The quality a {@code wearing} entry names; null for the common quality (an entry that is a plain prototype). */
    public static Quality ofWorn(String entry) {
        for (Quality quality : values()) {
            if (entry.startsWith(quality.label + "-")) {
                return quality;
            }
        }
        return null;
    }

    /** The item prototype a {@code wearing} entry names: the entry without its quality's word. */
    public static String prototypeOfWorn(String entry) {
        Quality quality = ofWorn(entry);
        return quality == null ? entry : entry.substring(quality.label.length() + 1);
    }
}
