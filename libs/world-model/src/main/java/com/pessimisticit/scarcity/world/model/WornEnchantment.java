package com.pessimisticit.scarcity.world.model;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.EnumMap;
import java.util.Map;

/**
 * An {@link Enchantment} at work on whoever wears or wields its {@code item} (docs/items.md, "Enchantments").
 *
 * @param item the id of the item it comes from
 * @param charge how full it is; absent for one that isn't used up
 */
public record WornEnchantment(
        @JsonProperty(required = true) String item,
        @JsonProperty(required = true) Enchantment enchantment,
        Charge charge) {

    /** A little more than rounding takes off a whole charge. */
    private static final double ROUNDING = 1e-9;

    public WornEnchantment {
        Check.of("item").text(item);
        Check.of("enchantment").required(enchantment);
        if ((charge == null) != (enchantment.charges() == null)) {
            throw new IllegalArgumentException("charge: goes with an enchantment that has charges");
        }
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
        return new WornEnchantment(item, enchantment, new Charge(Math.max(0.0, share), time));
    }

    /** This, on a clock that is {@code seconds} later. */
    WornEnchantment later(double seconds) {
        return charge == null ? this
                : new WornEnchantment(item, enchantment, new Charge(charge.share(), charge.at() + seconds));
    }
}
