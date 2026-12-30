package com.pessimisticit.scarcity.world.model.item;

import com.pessimisticit.scarcity.world.model.ArmourStats;
import com.pessimisticit.scarcity.world.model.Check;
import com.pessimisticit.scarcity.world.model.Enchantment;
import com.pessimisticit.scarcity.world.model.Item;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.Quality;
import com.pessimisticit.scarcity.world.model.Slot;
import com.pessimisticit.scarcity.world.model.StoredResource;
import com.pessimisticit.scarcity.world.model.rules.EquipAction;
import java.util.EnumSet;
import java.util.List;
import java.util.stream.Stream;

/**
 * An item a creature can wear or wield (docs/items.md, "Equipment"): {@code slots}, from its class, are those
 * it fills, and {@code equipped} says one does. Its hooks answer questions about the wearer and never change it:
 * what it lets the wearer do ({@link #actions}), and what it adds to its protection ({@link #protection}) and
 * evasion ({@link #evasion}). So nothing is undone when it comes off. A piece may be made with a {@link Quality}
 * ({@link #withQuality}).
 */
@StoredResource
public abstract class Equippable extends Item {

    private List<Slot> slots;
    private Boolean equipped;
    private Quality quality;
    private Enchantment enchantment;

    /** A unique item class's blank, of {@code grams}, filling {@code slots}. */
    protected Equippable(String prototype, String name, double grams, List<Slot> slots) {
        super(prototype, name, Measure.UNIQUE, grams);
        this.slots = slots;
    }

    @Override
    public final List<Slot> slots() {
        return slots;
    }

    @Override
    public final boolean equipped() {
        return equipped != null;
    }

    @Override
    public final Quality quality() {
        return quality;
    }

    /** What it does for whoever wears or wields it (docs/items.md, "Enchantments"); null for nothing. */
    public final Enchantment enchantment() {
        return enchantment;
    }

    /**
     * This item enchanted with {@code newEnchantment}, which its name says last ({@code fine longsword of cleaving
     * (3)}).
     *
     * @throws IllegalArgumentException if it is enchanted already
     */
    public final Equippable withEnchantment(Enchantment newEnchantment) {
        Check.of("enchantment").required(newEnchantment);
        if (enchantment != null) {
            throw new IllegalArgumentException("enchantment: " + name() + " has one already");
        }
        Equippable copy = copy();
        copy.enchantment = newEnchantment;
        copy.remake(name() + " of " + newEnchantment.title(), 1.0);
        copy.validate();
        return copy;
    }

    /** {@code equip}, beside what any item offers. */
    @Override
    public final List<String> offered() {
        return Stream.concat(Stream.of(EquipAction.NAME), super.offered().stream()).toList();
    }

    /** The actions it lets its wearer take while equipped, beside the wearer's own; none by default. */
    public List<String> actions() {
        return List.of();
    }

    /** What it protects with; null for a piece that is no armour. */
    public ArmourStats armour() {
        return null;
    }

    /** What it adds to its wearer's armour while equipped; null when nothing. */
    public Protection protection() {
        return null;
    }

    /**
     * What it adds to its wearer's evasion bonus while equipped (action-types.md, {@code melee-attack}); 0 by default.
     */
    public double evasion() {
        return 0.0;
    }

    @Override
    public final Equippable withEquipped(boolean newEquipped) {
        Equippable copy = copy();
        copy.equipped = newEquipped ? Boolean.TRUE : null;
        copy.validate();
        return copy;
    }

    @Override
    public final Item of(double grams) {
        Equippable copy = (Equippable) super.of(grams);
        copy.equipped = null;
        return copy;
    }

    /**
     * This item made with {@code quality} (docs/items.md, "Quality"): its name behind the quality's, its mass and
     * the values its class says ({@link #scale}) times the quality's factors. For a piece of the common quality.
     *
     * @throws IllegalArgumentException if it has a quality already, or its class takes none
     */
    public final Equippable withQuality(Quality newQuality) {
        Check.of("quality").required(newQuality);
        if (quality != null || enchantment != null) {
            throw new IllegalArgumentException("quality: " + prototype() + " is made already, as " + name());
        }
        Equippable copy = copy();
        copy.quality = newQuality;
        copy.remake(newQuality.label() + " " + name(), newQuality.mass());
        copy.scale(newQuality);
        copy.validate();
        return copy;
    }

    /** Whether it can be made with a quality ({@link #withQuality}): its class has values for one to change. */
    public boolean takesQuality() {
        return true;
    }

    /**
     * Sets, on a fresh copy, its values times {@code factors}' ({@link #withQuality}).
     *
     * @throws IllegalArgumentException if its class takes no quality
     */
    protected abstract void scale(Quality factors);

    @Override
    protected void validate() {
        super.validate();
        equipped = Boolean.FALSE.equals(equipped) ? null : equipped;
        Check.of("slots").required(slots);
        if (slots.isEmpty()) {
            throw new IllegalArgumentException("slots: an equippable item fills at least one");
        }
        slots.forEach(slot -> Check.of("slots").required(slot));
        EnumSet<Slot> set = EnumSet.copyOf(slots);
        if (set.size() != slots.size()) {
            throw new IllegalArgumentException("slots: a slot listed twice in " + slots);
        }
        slots = List.copyOf(set);
    }
}
