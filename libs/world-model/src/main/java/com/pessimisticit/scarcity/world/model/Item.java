package com.pessimisticit.scarcity.world.model;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonPropertyOrder;
import java.util.EnumSet;
import java.util.List;
import java.util.random.RandomGenerator;

/**
 * A thing that can't act and can be picked up (docs/resources.md, "Items and stashes"): it lies in a
 * {@link Stash}, or a creature carries it. Its {@link Measure} comes from its prototype: a {@code count} item
 * has a whole {@code count} of at least 1, and a {@code mass} or {@code unique} item has none.
 * {@code mass} is the total, in grams, always above 0. Two {@code count} or two {@code mass} items
 * with the same prototype are alike and {@link #combine}; a {@code unique} item is like no other.
 * {@code slots} (from its prototype, only on a {@code unique} item) are those it fills when a creature
 * equips it, and {@code equipped} says one does (docs/resources.md, "Equipment"). {@code weapon}, from its
 * prototype and varied when it is made ({@link #varied}), is what a blow with it is struck with, or what it does
 * thrown (docs/resources.md, "Weapons"); absent on an item that is no weapon. {@code armour}, likewise, is what it
 * protects with when worn (docs/resources.md, "Armour"); absent on an item that is none. {@code shield}, from its
 * prototype, is the evasion it adds while equipped; absent on an item that is none.
 */
@StoredResource
@JsonPropertyOrder({"resourceKind", "id", "version", "children", "prototype", "name", "measure", "count", "mass",
    "slots", "weapon", "armour", "shield", "equipped"})
public final class Item extends Resource {

    /** How an item is reckoned: by number (pebbles), by weight (rubble), or as one of a kind (a sword). */
    public enum Measure {
        @JsonProperty("count") COUNT,
        @JsonProperty("mass") MASS,
        @JsonProperty("unique") UNIQUE
    }

    private String prototype;
    private String name;
    private Measure measure;
    private Double count;
    private Double mass;
    private List<Slot> slots;
    private Weapon weapon;
    private Armour armour;
    private Shield shield;
    private Boolean equipped;

    /** For Jackson. */
    private Item() {
    }

    @Override
    public ResourceKind resourceKind() {
        return ResourceKind.ITEM;
    }

    public String prototype() {
        return prototype;
    }

    public String name() {
        return name;
    }

    public Measure measure() {
        return measure;
    }

    /** How many; null for a {@code mass} or {@code unique} item. */
    public Double count() {
        return count;
    }

    /** Grams, all of it. */
    public double mass() {
        return mass;
    }

    /** The slots it fills when equipped, in {@link Slot} order; empty when it can't be. */
    public List<Slot> slots() {
        return slots == null ? List.of() : slots;
    }

    /** What a blow with it is struck with; null when it is no weapon. */
    public Weapon weapon() {
        return weapon;
    }

    /** What it protects with when worn; null when it is no armour. */
    public Armour armour() {
        return armour;
    }

    /** What it adds to its holder's evasion while equipped; null when it is no shield. */
    public Shield shield() {
        return shield;
    }

    /**
     * The same item with its weapon ({@link Weapon#vary}) and then its armour ({@link Armour#vary}) varied about
     * this one's, unlogged; itself when it has neither.
     */
    public Item varied(RandomGenerator rng) {
        if (weapon == null && armour == null) {
            return this;
        }
        Item copy = copy();
        copy.weapon = weapon == null ? null : weapon.vary(rng);
        copy.armour = armour == null ? null : armour.vary(rng);
        return copy;
    }

    /**
     * This item made with {@code quality} (docs/resources.md, "Quality"): its prototype and name behind the
     * quality's, its mass, weapon damage and accuracy, armour protection and shield evasion times its factors.
     * Meant for a plain prototype, which has no quality yet.
     *
     * @throws IllegalArgumentException if it is no weapon or armour
     */
    public Item withQuality(Quality quality) {
        if (weapon == null && armour == null) {
            throw new IllegalArgumentException("quality: " + prototype + " is no weapon or armour");
        }
        Item copy = copy();
        copy.prototype = quality.prototypeOf(prototype);
        copy.name = quality.label() + " " + name;
        copy.mass = mass * quality.mass();
        copy.weapon = weapon == null ? null : weapon.scaled(quality.damage(), quality.accuracy());
        copy.armour = armour == null ? null : armour.scaled(quality.protection());
        copy.shield = shield == null ? null : shield.scaled(quality.accuracy());
        copy.validate();
        return copy;
    }

    /** Whether the creature that holds it wears or wields it. */
    public boolean equipped() {
        return equipped != null;
    }

    /** The same item worn ({@code true}) or not; only one with {@link #slots()} can be. */
    public Item withEquipped(boolean newEquipped) {
        Item copy = copy();
        copy.equipped = newEquipped ? Boolean.TRUE : null;
        copy.validate();
        return copy;
    }

    /** Whether {@code other} is alike: the same prototype, and neither is {@code unique}. */
    public boolean likes(Item other) {
        return measure != Measure.UNIQUE && other.measure != Measure.UNIQUE && prototype.equals(other.prototype);
    }

    /** This item with {@code other}'s mass, and its count for a {@code count} item, added; this one's id. */
    public Item combine(Item other) {
        if (!likes(other)) {
            throw new IllegalArgumentException("item: a " + other.measure + " " + other.prototype
                    + " doesn't combine with a " + measure + " " + prototype);
        }
        Item copy = copy();
        copy.mass = mass + other.mass;
        copy.count = count == null ? null : count + other.count;
        copy.validate();
        return copy;
    }

    /** One of a {@code count} or {@code unique} item, or a {@code mass} item, of {@code grams}; not equipped. */
    public Item of(double grams) {
        Item copy = copy();
        copy.mass = grams;
        copy.count = measure == Measure.COUNT ? 1.0 : null;
        copy.equipped = null;
        copy.validate();
        return copy;
    }

    @Override
    protected void validate() {
        super.validate();
        Check.text(prototype, "prototype");
        Check.text(name, "name");
        Check.required(measure, "measure");
        Check.required(mass, "mass");
        Check.positive(mass, "mass");
        if (measure == Measure.COUNT) {
            Check.required(count, "count");
            if (count < 1.0 || count != Math.rint(count)) {
                throw new IllegalArgumentException("count: a whole number of at least 1, got " + count);
            }
        } else if (count != null) {
            throw new IllegalArgumentException("count: only a count item has one");
        }
        validateSlots();
    }

    private void validateSlots() {
        equipped = Boolean.FALSE.equals(equipped) ? null : equipped;
        if (slots == null || slots.isEmpty()) {
            slots = null;
            if (equipped != null) {
                throw new IllegalArgumentException("equipped: an item with no slots can't be");
            }
            return;
        }
        slots.forEach(slot -> Check.required(slot, "slots"));
        EnumSet<Slot> set = EnumSet.copyOf(slots);
        if (set.size() != slots.size()) {
            throw new IllegalArgumentException("slots: a slot listed twice in " + slots);
        }
        if (measure != Measure.UNIQUE) {
            throw new IllegalArgumentException("slots: only a unique item has them");
        }
        slots = List.copyOf(set);
    }
}
