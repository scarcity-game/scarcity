package com.pessimisticit.scarcity.world.model.rules;

/**
 * Where a channel is heading, as a velocity: the entity's position now moves by
 * ({@code vx}, {@code vy}) per unit of game time until the action ends, or until game time {@code until}, when its
 * pace changes and it has to be asked again. The engine forecasts contacts from it ({@link Contacts}).
 */
public record Motion(double vx, double vy, double until) {

    /** Standing still. */
    public static final Motion STILL = new Motion(0.0, 0.0);

    /** A motion that stays the same as long as it lasts. */
    public Motion(double vx, double vy) {
        this(vx, vy, Double.POSITIVE_INFINITY);
    }
}
