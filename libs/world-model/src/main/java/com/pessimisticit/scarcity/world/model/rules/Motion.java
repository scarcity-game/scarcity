package com.pessimisticit.scarcity.world.model.rules;

import com.pessimisticit.scarcity.world.model.Vector;

/**
 * Where a channel is heading: the entity's position now moves by {@code velocity} per unit of game time until the
 * action ends, or until game time {@code until}, when its pace changes and it has to be asked again. The engine
 * forecasts contacts from it ({@link Contacts}).
 *
 * @param upTo how near to whom the action ends early; null: it doesn't for that
 */
public record Motion(Vector velocity, double until, UpTo upTo) {

    /** Standing still. */
    public static final Motion STILL = new Motion(Vector.ZERO);

    /** A motion that stays the same as long as it lasts. */
    public Motion(Vector velocity) {
        this(velocity, Double.POSITIVE_INFINITY, null);
    }
}
