package com.pessimisticit.scarcity.world.model;

import java.util.List;

/**
 * What game time does to an entity by itself, asked for and never ticked: of all entities only a {@link Creature} heals
 * ({@link #asOf}) and has {@link TimedEffect}s (docs/creatures.md, "Timed effects"), and for any other everything here
 * is as if nothing worked on it. So a rule asks any entity, and doesn't look at what kind it is.
 */
public abstract class Affectable extends Resource {

    /** The entity as of game time {@code time}: a hurt creature with the hp it has regained ({@link Creature#asOf}). */
    @SuppressWarnings("unused")
    public Entity asOf(double time) {
        return (Entity) this;
    }

    /** What works on it at {@code time}, in the order it began. */
    @SuppressWarnings("unused")
    public List<TimedEffect> timedEffects(double time) {
        return List.of();
    }

    /**
     * {@code value}, its {@code capacity}, as the timed effects that work on it at {@code time} change it. The one place
     * they do: a rule that uses such a number reads it through here, at the time it uses it.
     */
    public final double changed(Capacity capacity, double value, double time) {
        double changed = value;
        for (TimedEffect effect : timedEffects(time)) {
            changed = effect.changed(capacity, changed);
        }
        return changed;
    }

    /** The first time after {@code time} at which an effect on its {@code capacity} ends; infinity when none works. */
    public final double changesAt(Capacity capacity, double time) {
        return timedEffects(time).stream().filter(effect -> effect.changes().containsKey(capacity))
                .mapToDouble(TimedEffect::until).min().orElse(Double.POSITIVE_INFINITY);
    }

    /**
     * The same entity, as of {@code from} on one area's clock, on the clock of another area where it is {@code to} now:
     * what it keeps by game time goes on from where it was.
     */
    @SuppressWarnings("unused")
    public Entity onClock(double from, double to) {
        return (Entity) this;
    }
}
