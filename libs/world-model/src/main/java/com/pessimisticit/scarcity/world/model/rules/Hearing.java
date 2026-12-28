package com.pessimisticit.scarcity.world.model.rules;

import com.pessimisticit.scarcity.world.model.Capacity;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Soft;

/**
 * How well {@code listener} hears (docs/actions.md, "Hearing"): certain, never a draw. Walls don't muffle anything.
 *
 * @param listener the creature that listens, which has a position
 * @param time the game time it listens at
 */
public record Hearing(Entity listener, double time) {

    /** The skill of hearing: discovered by hearing something out of sight. */
    public static final String LISTENING = "listening";

    /** The {@code k} of listening's {@link Soft} curve, as every skill's. */
    public static final double LISTENING_K = 9.0;

    /** The {@code k} of intelligence's {@link Soft} curve. */
    public static final double INTELLIGENCE_K = 10.0;

    /** The faintest noise, as it reaches the listener, that one with no listening and no attributes hears. */
    public static final double FAINTEST = 1.0;

    /**
     * How much fainter a noise than {@link #FAINTEST} it hears: the product of listening's and intelligence's factors,
     * as what works on it changes it.
     */
    public double keenness() {
        Entity now = listener.affected(time);
        double skill = listeningFactor(now.skill(LISTENING));
        return listener.changed(Capacity.HEARING, now.attributes() == null ? skill
                : skill * intelligenceFactor(now.attributes().intelligence()), time);
    }

    /** What {@code level} of the skill multiplies {@link #keenness} by: {@code 1 + soft(level, LISTENING_K)}. */
    public static double listeningFactor(double level) {
        return 1 + new Soft(LISTENING_K).of(level);
    }

    /** What {@code intelligence} multiplies {@link #keenness} by: {@code 1 + soft(intelligence, INTELLIGENCE_K)}. */
    public static double intelligenceFactor(double intelligence) {
        return 1 + new Soft(INTELLIGENCE_K).of(intelligence);
    }

    /** Whether it hears a noise that reaches it as loud as {@code loudness}. */
    public boolean hears(double loudness) {
        return loudness * keenness() >= FAINTEST;
    }
}
