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
 * @param hpPerSecond what it regains now; 0 when it is whole
 * @param fullHpPerSecond what it regains when nothing holds it back, without what mends it for a while
 * @param secondsUntilWhole null when it is whole
 * @param heldBack the share of its regeneration the last blow still holds back
 * @param secondsUntilRecovered until no more than {@link #RECOVERED} is held back; null when that is so already
 */
public record Health(double hp, Breakdown maxHp, Breakdown hpPerSecond, Breakdown fullHpPerSecond,
        Double secondsUntilWhole, double heldBack, Double secondsUntilRecovered) {

    /** The share held back that counts as recovered from a blow: it fades for ever, never quite to 0. */
    static final double RECOVERED = 0.05;

    /** The health of the creature, which has a max hp. */
    static Health of(Factors factors) {
        Creature creature = (Creature) factors.own();
        Breakdown full = fullRate(factors, creature);
        boolean whole = creature.healing() == null;
        double share = whole ? 0.0 : creature.healing().share();
        Breakdown now = Breakdown.of("full-rate", full)
                .with(Operation.MULTIPLY, whole ? "whole" : "not-held-back", share);
        if (!whole) {
            now = factors.affected(now, Operation.ADD, Capacity.MENDING);
        }
        double recovered = whole ? 0.0 : creature.healing().secondsUntilHeldBack(RECOVERED);
        return new Health(creature.hp(), maxHp(factors, creature), now, full, orNull(creature.secondsUntilWhole()),
                whole ? 0.0 : creature.healing().suppression(), recovered > 0.0 ? recovered : null);
    }

    private static Double orNull(OptionalDouble seconds) {
        return seconds.isPresent() ? seconds.getAsDouble() : null;
    }

    /** Max hp is always the untoughened hp times the toughness factor, so the one is known from the other two. */
    private static Breakdown maxHp(Factors factors, Creature creature) {
        Breakdown toughness = factors.toughness();
        return factors.withToughness(Breakdown.of("body", creature.maxHp() / toughness.value()))
                .totalling(creature.maxHp());
    }

    private static Breakdown fullRate(Factors factors, Creature creature) {
        Breakdown rate = Breakdown.of("max-hp", creature.maxHp())
                .with(Operation.MULTIPLY, "regeneration-share", creature.regenerationShare());
        Attributes attributes = factors.entity().attributes();
        if (attributes != null) {
            rate = rate.with(Operation.MULTIPLY, "attributes", Breakdown.of(Breakdown.ONE, 1.0)
                    .with(Operation.ADD, StatEffects.STRENGTH, factors.strengthsRegeneration())
                    .with(Operation.ADD, StatEffects.DEXTERITY, factors.dexteritysRegeneration())
                    .totalling(attributes.regenerationFactor()));
        }
        return rate.totalling(creature.hpPerSecond(factors.time()));
    }
}
