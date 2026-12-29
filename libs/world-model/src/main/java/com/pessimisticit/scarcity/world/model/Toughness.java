package com.pessimisticit.scarcity.world.model;

/** A level of the {@link Progression#TOUGHNESS} skill, and what it does to max hp. */
public record Toughness(double level) {

    /**
     * What it multiplies max hp by: {@code 1 + soft(level, Progression.TOUGHNESS_K)}; 1 at 0. {@link Growth}
     * keeps a creature's max hp to it.
     */
    public double factor() {
        return 1 + new Soft(Progression.TOUGHNESS_K).of(level);
    }
}
