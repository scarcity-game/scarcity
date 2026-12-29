package com.pessimisticit.scarcity.combat;

import com.pessimisticit.scarcity.world.model.DamageType;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.rules.Breakdown;
import java.util.Arrays;

/**
 * How loud a blow that does {@code damageTypes} is (docs/action-types.md, "Combat"), a metre away: as its loudest type.
 *
 * @param damageTypes how the blow's damage splits
 */
record Din(DamageTypes damageTypes) {

    /** A miss, as a share of a hit. */
    static final double MISS = 0.5;

    static final double PIERCING = 50.0;
    static final double SLASHING = 95.0;
    static final double BLUDGEONING = 155.0;

    /** How loud a hit is. */
    double hit() {
        return Arrays.stream(DamageType.values()).filter(type -> damageTypes.of(type) > 0)
                .mapToDouble(Din::of).max().orElseThrow();
    }

    /** How loud a blow is that did {@code hit}, or missed. */
    double of(boolean hit) {
        return hit ? hit() : hit() * MISS;
    }

    private static double of(DamageType type) {
        return switch (type) {
            case PIERCING -> PIERCING;
            case SLASHING -> SLASHING;
            case BLUDGEONING -> BLUDGEONING;
        };
    }

    /** {@link #hit}, which is the loudness of the loudest type. */
    Breakdown ofHit() {
        double loudest = hit();
        DamageType type = Arrays.stream(DamageType.values())
                .filter(each -> damageTypes.of(each) > 0 && of(each) == loudest)
                .findFirst().orElseThrow();
        return Breakdown.of("damage-type", type.wireName(), loudest);
    }

    Breakdown ofMiss() {
        return Breakdown.of("hit", ofHit()).with(Breakdown.Operation.MULTIPLY, "miss", MISS).totalling(of(false));
    }
}
