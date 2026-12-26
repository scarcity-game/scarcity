package com.pessimisticit.scarcity.world.model;

/** A level of the {@link Progression#TOUGHNESS} skill, and what it does to max hp. */
public record Toughness(double level) {

    /**
     * What it multiplies max hp by: {@code 1 + soft(level, Progression.TOUGHNESS_K)}; 1 at 0. A creature's max
     * hp is always its untoughened hp (its race's or species', plus what its levels added) times this, so every rule
     * that changes its toughness or adds hp keeps that true ({@link Growth}).
     */
    public double factor() {
        return 1 + new Soft(Progression.TOUGHNESS_K).of(level);
    }
}
