package com.pessimisticit.scarcity.world.model;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.EnumMap;
import java.util.Map;

/**
 * An {@link Enchantment} at work on whoever wears or wields its {@code item} (docs/items.md, "Enchantments"), or on a
 * mob whose own it is (docs/creatures.md, "Variants").
 *
 * @param item the id of the item it comes from; absent for a mob's own
 * @param charge how full it is; absent for one that isn't used up
 * @param worth what it multiplies the experience of killing that mob by; absent for an item's
 */
public record WornEnchantment(
        String item,
        @JsonProperty(required = true) Enchantment enchantment,
        Charge charge,
        Double worth) {

    /** A little more than rounding takes off a whole charge. */
    private static final double ROUNDING = 1e-9;

    public WornEnchantment {
        if ((item == null) == (worth == null)) {
            throw new IllegalArgumentException("worth: goes with a mob's own enchantment, and item with an item's");
        }
        Check.of("worth").optionalPositive(worth);
        Check.of("enchantment").required(enchantment);
        if ((charge == null) != (enchantment.charges() == null)) {
            throw new IllegalArgumentException("charge: goes with an enchantment that has charges");
        }
    }

    /** That of {@code item}. */
    public WornEnchantment(String item, Enchantment enchantment, Charge charge) {
        this(item, enchantment, charge, null);
    }

    /** A new mob's own, full at the start of its area's time. */
    public static WornEnchantment own(Enchantment enchantment, double worth) {
        return new WornEnchantment(null, enchantment, enchantment.charges() == null ? null : new Charge(1.0, 0.0),
                worth);
    }

    /** It is {@code share} full, 0 to 1, at the game time {@code at}, and fills up from there. */
    public record Charge(@JsonProperty(required = true) double share, @JsonProperty(required = true) double at) {

        public Charge {
            Check.of("share").probability(share);
            Check.of("at").finite(at);
        }

        private double at(double time, double refill) {
            return Math.min(1.0, share + Math.max(0.0, time - at) / refill);
        }
    }

    /** That of {@code item}, put on at {@code time}: empty, or one could swap it for another that is full. */
    static WornEnchantment putOn(String item, Enchantment enchantment, double time) {
        return new WornEnchantment(item, enchantment, enchantment.charges() == null ? null : new Charge(0.0, time));
    }

    /** What it changes on a creature with {@code maxHp}. */
    Working working(double maxHp) {
        Map<Capacity, Double> changes = new EnumMap<>(Capacity.class);
        changes.putAll(enchantment.changes());
        if (enchantment.mending() != null) {
            changes.put(Capacity.MENDING, enchantment.mending().of(maxHp));
        }
        return new Working("enchantment", enchantment.name(), changes, enchantment.skills(),
                Double.POSITIVE_INFINITY);
    }

    /** How much of {@code use} it has at {@code time}: whole ones only, of what comes in ones. */
    double left(Uses.Use use, double maxHp, double time) {
        Enchantment.Charges charges = enchantment.charges();
        if (charges == null || charges.use() != use) {
            return 0.0;
        }
        double left = charge.at(time, charges.refill()) * charges.amount().of(maxHp);
        return use.whole() ? Math.floor(left + ROUNDING) : left;
    }

    /** This with {@code amount} of its charge spent at {@code time}, no more than it has. */
    WornEnchantment spent(double amount, double maxHp, double time) {
        Enchantment.Charges charges = enchantment.charges();
        double share = charge.at(time, charges.refill()) - amount / charges.amount().of(maxHp);
        return new WornEnchantment(item, enchantment, new Charge(Math.max(0.0, share), time), worth);
    }

    /** This, on a clock that is {@code seconds} later. */
    WornEnchantment later(double seconds) {
        return charge == null ? this
                : new WornEnchantment(item, enchantment, new Charge(charge.share(), charge.at() + seconds), worth);
    }
}
