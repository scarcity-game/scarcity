package com.pessimisticit.scarcity.world.model;

import java.util.ArrayList;
import java.util.List;

/** All that a creature is stored with that works on it for a while, in the order it began; one may have ended. */
record EffectList(List<TimedEffect> timedEffects) {

    static final EffectList NONE = new EffectList(List.of());

    EffectList {
        timedEffects = List.copyOf(timedEffects);
    }

    /** What to keep of it: null for none. */
    List<TimedEffect> stored() {
        return timedEffects.isEmpty() ? null : timedEffects;
    }

    /** Those that work at {@code time}. */
    List<TimedEffect> at(double time) {
        return timedEffects.stream().filter(effect -> effect.worksAt(time)).toList();
    }

    /** How many of {@code use} those that work at {@code time} have left. */
    double left(Uses.Use use, double time) {
        return at(time).stream().mapToDouble(effect -> effect.left(use)).sum();
    }

    /** These as of {@code time}, on a creature that is {@code whole} then or not: without what is over. */
    EffectList asOf(double time, boolean whole) {
        return new EffectList(at(time).stream().filter(effect -> !whole || !effect.overWhenWhole(time)).toList());
    }

    /** These and {@code effect}, which begins at {@code time}: with the one of its kind if that still works. */
    EffectList with(TimedEffect effect, double time) {
        List<TimedEffect> with = new ArrayList<>();
        TimedEffect all = effect;
        for (TimedEffect each : at(time)) {
            if (each.name().equals(effect.name())) {
                all = each.and(effect);
            } else {
                with.add(each);
            }
        }
        with.add(all);
        return new EffectList(with);
    }

    /** These with {@code amount} of {@code use} spent at {@code time}, of the first that has any and then the next. */
    EffectList spent(Uses.Use use, double amount, double time) {
        List<TimedEffect> left = new ArrayList<>();
        double rest = amount;
        for (TimedEffect effect : timedEffects) {
            double part = effect.worksAt(time) ? Math.min(rest, effect.left(use)) : 0.0;
            if (part > 0.0) {
                effect.spent(part, time).ifPresent(left::add);
                rest -= part;
            } else {
                left.add(effect);
            }
        }
        return new EffectList(left);
    }

    /** These after a blow at {@code time}. */
    EffectList fought(double time) {
        return new EffectList(timedEffects.stream()
                .map(effect -> effect.worksAt(time) ? effect.fought(time) : effect).toList());
    }

    /** These on a clock that is {@code seconds} later. */
    EffectList later(double seconds) {
        return new EffectList(timedEffects.stream().map(effect -> effect.later(seconds)).toList());
    }
}
