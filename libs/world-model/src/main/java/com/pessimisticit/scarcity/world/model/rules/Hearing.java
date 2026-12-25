package com.pessimisticit.scarcity.world.model.rules;

import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Soft;

/**
 * How well {@code listener} hears (docs/actions.md, "Hearing"): certain, never a draw. Walls don't muffle anything.
 *
 * @param listener the creature that listens, which has a position
 */
public record Hearing(Entity listener) {

    /** The skill of hearing: discovered by hearing something out of sight. */
    public static final String LISTENING = "listening";

    /** The {@code k} of listening's {@link Soft} curve, as every skill's. */
    public static final double LISTENING_K = 9.0;

    /** The {@code k} of intelligence's {@link Soft} curve. */
    public static final double INTELLIGENCE_K = 10.0;

    /** The faintest noise, as it reaches the listener, that one with no listening and no attributes hears. */
    public static final double FAINTEST = 1.0;

    /** How much fainter a noise than {@link #FAINTEST} it hears: the product of listening's and intelligence's factors. */
    public double keenness() {
        double skill = 1 + Soft.of(listener.skill(LISTENING), LISTENING_K);
        return listener.attributes() == null ? skill
                : skill * (1 + Soft.of(listener.attributes().intelligence(), INTELLIGENCE_K));
    }

    /** Whether it hears a noise that reaches it as loud as {@code loudness}. */
    public boolean hears(double loudness) {
        return loudness * keenness() >= FAINTEST;
    }
}
