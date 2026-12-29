package com.pessimisticit.scarcity.world.model;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * All that works on a creature with {@code maxHp}: its timed effects, in the order they began, and the enchantments of
 * what it wears, in slot order.
 */
record Works(EffectList effects, List<WornEnchantment> enchantments, double maxHp) {

    Works {
        enchantments = List.copyOf(enchantments);
    }

    /** What to keep of the enchantments: null for none. */
    List<WornEnchantment> storedEnchantments() {
        return enchantments.isEmpty() ? null : enchantments;
    }

    /** What is at work at {@code time}. */
    List<Working> at(double time) {
        return Stream.concat(effects.at(time).stream().map(TimedEffect::working),
                enchantments.stream().map(worn -> worn.working(maxHp))).toList();
    }

    /** Those at work at {@code time} that change {@code capacity} and count ({@link Entity#working}). */
    List<Working> counting(Capacity capacity, double time) {
        List<Working> changing = at(time).stream().filter(each -> each.changes().containsKey(capacity)).toList();
        if (capacity.adds() || changing.size() < 2) {
            return changing;
        }
        Working raises = null;
        Working lowers = null;
        for (Working each : changing) {
            double amount = each.changes().get(capacity);
            if (amount >= 1.0 && (raises == null || amount > raises.changes().get(capacity))) {
                raises = each;
            } else if (amount < 1.0 && (lowers == null || amount < lowers.changes().get(capacity))) {
                lowers = each;
            }
        }
        List<Working> counting = new ArrayList<>();
        Optional.ofNullable(raises).ifPresent(counting::add);
        Optional.ofNullable(lowers).ifPresent(counting::add);
        return counting;
    }

    /** The levels all of them add to {@code skill}: nothing that works for a while adds any. */
    double added(String skill) {
        return enchantments.stream().mapToDouble(worn -> worn.enchantment().skills().getOrDefault(skill, 0.0)).sum();
    }

    /** How much of {@code use} there is at {@code time}. */
    double left(Uses.Use use, double time) {
        return effects.left(use, time)
                + enchantments.stream().mapToDouble(worn -> worn.left(use, maxHp, time)).sum();
    }

    /**
     * These with {@code amount} of {@code use} spent at {@code time}, no more than there is: of the timed effects
     * first, which are lost if they aren't used.
     */
    Works spent(Uses.Use use, double amount, double time) {
        double rest = Math.max(0.0, amount - effects.left(use, time));
        List<WornEnchantment> after = new ArrayList<>();
        for (WornEnchantment worn : enchantments) {
            double part = Math.min(rest, worn.left(use, maxHp, time));
            after.add(part > 0.0 ? worn.spent(part, maxHp, time) : worn);
            rest -= part;
        }
        return new Works(effects.spent(use, amount, time), after, maxHp);
    }

    /** These with the effects {@code newEffects}. */
    Works with(EffectList newEffects) {
        return new Works(newEffects, enchantments, maxHp);
    }

    /** These on a clock that is {@code seconds} later. */
    Works later(double seconds) {
        return new Works(effects.later(seconds), enchantments.stream().map(worn -> worn.later(seconds)).toList(),
                maxHp);
    }
}
