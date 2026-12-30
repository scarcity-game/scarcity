package com.pessimisticit.scarcity.combat;

import com.pessimisticit.scarcity.world.model.Attributes;
import com.pessimisticit.scarcity.world.model.Capacity;
import com.pessimisticit.scarcity.world.model.Creature;
import com.pessimisticit.scarcity.world.model.rules.Breakdown;
import com.pessimisticit.scarcity.world.model.rules.Breakdown.Operation;
import java.util.OptionalDouble;

/**
 * A creature's hp and how it comes back (docs/creatures.md, "Regeneration"). Seconds are game time, and all is as if
 * nothing strikes it.
 *
 * @param hpPerSecond its regeneration, whole or not, with what mends it for a while
 * @param secondsUntilWhole null when it is whole
 */
public record Health(double hp, Breakdown maxHp, Breakdown hpPerSecond, Double secondsUntilWhole) {

    /** The health of the creature, which has a max hp. */
    static Health of(Factors factors) {
        Creature creature = (Creature) factors.own();
        return new Health(creature.hp(), maxHp(factors, creature),
                factors.affected(rate(factors, creature), Operation.ADD, Capacity.MENDING),
                orNull(creature.secondsUntilWhole()));
    }

    private static Double orNull(OptionalDouble seconds) {
        return seconds.isPresent() ? seconds.getAsDouble() : null;
    }

    /** Max hp is always the hp of its body times these factors, so that is known from the rest. */
    private static Breakdown maxHp(Factors factors, Creature creature) {
        Breakdown toughness = factors.toughness();
        Attributes attributes = creature.attributes();
        double most = creature.maxHp() / toughness.value();
        Breakdown body = attributes == null ? Breakdown.of("body", most)
                : Breakdown.of("body", most / attributes.healthFactor())
                        .with(Operation.MULTIPLY, Factors.ATTRIBUTES, factors.maxHpFactor());
        return factors.withToughness(body).totalling(creature.maxHp());
    }

    private static Breakdown rate(Factors factors, Creature creature) {
        Breakdown rate = Breakdown.of("share-of-max-hp", Breakdown.of("max-hp", creature.maxHp())
                .with(Operation.MULTIPLY, "regeneration-share", creature.regenerationShare()));
        if (factors.entity().attributes() != null) {
            rate = rate.with(Operation.MULTIPLY, Factors.ATTRIBUTES, factors.regenerationFactor());
        }
        return rate.totalling(creature.hpPerSecond(factors.time()));
    }
}
