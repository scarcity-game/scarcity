package com.pessimisticit.scarcity.world.model;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonPropertyOrder;
import com.fasterxml.jackson.annotation.JsonSetter;
import java.util.List;
import java.util.Optional;
import java.util.random.RandomGenerator;

/**
 * A thing that can't act and can be picked up (docs/items.md, "Items and stashes"): it lies in a
 * {@link Stash}, or a creature carries it. Items are classes, as mobs are ({@link ItemPrototypes}): {@code Item} → a
 * category that fills defaults as it narrows ({@code Equippable} → {@code Weapon} → {@code Blade}) → the item
 * ({@code Longsword}), whose prototype holds the numbers. Its {@link Measure} comes from its class: a {@code count}
 * item has a whole {@code count} of at least 1, and a {@code mass} or {@code unique} item has none. {@code mass} is
 * the total, in grams, always above 0. Two {@code count} or two {@code mass} items with the same prototype are alike
 * and {@link #combine}; a {@code unique} item is like no other. Only a {@code throwable} one can be thrown
 * ({@link #thrown}).
 */
@JsonPropertyOrder({"resourceKind", "id", "version", "children", "prototype", "name", "quality", "measure", "count",
    "mass", "slots", "weapon", "armour", "shield", "throwable", "equipped", "putDown", "look"})
public abstract class Item extends Resource {

    /** The action that a {@link #throwable} item offers (libs/combat's {@code Throw}). */
    public static final String THROW = "throw";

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
    private Boolean throwable;
    private Boolean putDown;

    /** An item class's blank, not validated yet: one of a {@code count} item, else that many grams. */
    protected Item(String prototype, String name, Measure measure, double mass) {
        this.prototype = prototype;
        this.name = name;
        this.measure = measure;
        this.mass = mass;
        this.count = measure == Measure.COUNT ? 1.0 : null;
    }

    @Override
    public final ResourceKind resourceKind() {
        return ResourceKind.ITEM;
    }

    public final String prototype() {
        return prototype;
    }

    public final String name() {
        return name;
    }

    public final Measure measure() {
        return measure;
    }

    /** How many; null for a {@code mass} or {@code unique} item. */
    public final Double count() {
        return count;
    }

    /** Grams, all of it. */
    public final double mass() {
        return mass;
    }

    /** How well it was made; null for the common quality, which has no name, and for a thing that takes none. */
    public Quality quality() {
        return null;
    }

    /** What it is drawn as by itself (docs/creatures.md, "Appearance"); null when it has no look. For clients. */
    @JsonProperty("look")
    public final Appearance.Worn look() {
        return Appearances.standard().lying(prototype, quality());
    }

    /** Read and dropped: {@link #look} is derived from the prototype and the quality. */
    @JsonSetter("look")
    @SuppressWarnings("unused")
    private void writtenLook(Appearance.Worn ignored) {
        // Derived again.
    }

    /** The slots it fills when equipped, in {@link Slot} order; empty when it can't be. */
    public List<Slot> slots() {
        return List.of();
    }

    /**
     * The actions it lets the creature that carries it take, equipped or not (docs/actions.md, "Start rules"):
     * {@code throw} for a {@link #throwable} one. What it offers only while equipped is {@code Equippable}'s.
     */
    public List<String> offered() {
        return throwable() ? List.of(THROW) : List.of();
    }

    /** Whether it and {@code other} fill a slot in common, so that only one of them can be equipped at once. */
    public final boolean sharesSlot(Item other) {
        return slots().stream().anyMatch(other.slots()::contains);
    }

    /** Whether the creature that holds it wears or wields it; never, for an item that can't be equipped. */
    public boolean equipped() {
        return false;
    }

    /**
     * The same item worn ({@code true}) or not; itself, not worn, for an item that can't be equipped.
     *
     * @throws IllegalArgumentException if it is to be worn and can't be
     */
    public Item withEquipped(boolean newEquipped) {
        if (newEquipped) {
            throw new IllegalArgumentException("equipped: a " + prototype + " can't be");
        }
        return this;
    }

    /** Whether somebody put it down where it lies: a walk doesn't pick it up (docs/actions.md, "Going somewhere"). */
    public final boolean putDown() {
        return putDown != null;
    }

    /** The same item, put down on purpose or not. */
    public final Item withPutDown(boolean newPutDown) {
        Item copy = copy();
        copy.putDown = newPutDown ? Boolean.TRUE : null;
        copy.validate();
        return copy;
    }

    /** Whether it is made to be thrown (docs/items.md, "Weapons"), as its class says. */
    public final boolean throwable() {
        return throwable != null;
    }

    /** In the constructor of an item class made to be thrown; it says what with ({@link #thrown}). */
    protected final void makeThrowable() {
        throwable = Boolean.TRUE;
    }

    /** What a {@link #throwable} item strikes with when thrown; null for a thing that is no weapon. */
    public WeaponStats thrown() {
        return null;
    }

    /** What may become of it where it lands when thrown; null for one that never breaks. */
    public Breakage breakage() {
        return null;
    }

    /**
     * How a thrown item breaks.
     *
     * @param chance the probability that it does
     * @param debris what it is then, of its mass
     */
    public record Breakage(double chance, ItemTemplate debris) {
        public Breakage {
            Check.of("chance").probability(chance);
            Check.of("debris").required(debris);
        }
    }

    /**
     * The same item with its values varied about this one's ({@link Draws#vary}, unlogged), as when the game makes
     * it; itself when it has none to vary.
     */
    public abstract Item varied(RandomGenerator rng);

    /** Whether {@code other} is alike: the same prototype, and neither is {@code unique}. */
    public final boolean likes(Item other) {
        return measure != Measure.UNIQUE && other.measure != Measure.UNIQUE && prototype.equals(other.prototype);
    }

    /** This item with {@code other}'s mass, and its count for a {@code count} item, added; this one's id. */
    public final Item combine(Item other) {
        if (!likes(other)) {
            throw new IllegalArgumentException("item: a " + other.measure + " " + other.prototype
                    + " doesn't combine with a " + measure + " " + prototype);
        }
        Item copy = copy();
        copy.mass = mass + other.mass;
        copy.count = count == null ? null : count + other.count;
        copy.putDown = putDown == null ? other.putDown : putDown;
        copy.validate();
        return copy;
    }

    /** A single one of it, not stored and not equipped: of a stack, one of its mean mass. */
    public final Item single() {
        return (count == null ? withEquipped(false) : of(mass / count)).unstored();
    }

    /** What is left of a stack without its {@link #single}, this one's id; empty when that was all of it. */
    public final Optional<Item> withoutSingle() {
        if (count == null || count == 1.0) {
            return Optional.empty();
        }
        Item copy = copy();
        copy.mass = mass - mass / count;
        copy.count = count - 1;
        copy.validate();
        return Optional.of(copy);
    }

    /** One of a {@code count} or {@code unique} item, or a {@code mass} item, of {@code grams}; not equipped. */
    public Item of(double grams) {
        Item copy = copy();
        copy.mass = grams;
        copy.count = measure == Measure.COUNT ? 1.0 : null;
        copy.validate();
        return copy;
    }

    /** Sets, on a fresh copy, the name and the mass times {@code massFactor}; for a quality ({@code Equippable}). */
    protected final void remake(String newName, double massFactor) {
        name = newName;
        mass = mass * massFactor;
    }

    @Override
    protected void validate() {
        super.validate();
        Check.of("prototype").text(prototype);
        Check.of("name").text(name);
        Check.of("measure").required(measure);
        Check.of("mass").required(mass);
        Check.of("mass").positive(mass);
        if (measure == Measure.COUNT) {
            Check.of("count").required(count);
            if (count < 1.0 || count != Math.rint(count)) {
                throw new IllegalArgumentException("count: a whole number of at least 1, got " + count);
            }
        } else if (count != null) {
            throw new IllegalArgumentException("count: only a count item has one");
        }
        throwable = Boolean.FALSE.equals(throwable) ? null : throwable;
        putDown = Boolean.FALSE.equals(putDown) ? null : putDown;
        if (throwable != null) {
            Check.of("throwable").required(thrown());
        }
    }
}
