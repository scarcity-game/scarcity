package com.pessimisticit.scarcity.world.model;

import java.util.Map;

/**
 * Something at work on a creature, a {@link TimedEffect} or a {@link WornEnchantment}, as far as numbers go.
 *
 * @param source what it is, as a {@code Breakdown}'s step names it
 * @param name its kind
 * @param changes the amount of each {@link Capacity} it changes, for that creature
 * @param skills the levels it adds to each skill
 * @param end the game time it stops at; infinity for no such time
 */
public record Working(String source, String name, Map<Capacity, Double> changes, Map<String, Double> skills,
        double end) {
}
