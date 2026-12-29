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

    /** All that is at work on it at {@code time}: its timed effects and the enchantments of what it wears. */
    @SuppressWarnings("unused")
    public List<Working> working(double time) {
        return List.of();
    }

    /**
     * What works on its {@code capacity} at {@code time} and counts: everything for one amounts are added to, else only
     * the strongest that raises it and the strongest that lowers it.
     */
    @SuppressWarnings("unused")
    public List<Working> working(Capacity capacity, double time) {
        return List.of();
    }

    /**
     * {@code value}, its {@code capacity}, as what works on it at {@code time} changes it. The one place that is done:
     * a rule that uses such a number reads it through here, at the time it uses it.
     */
    public final double changed(Capacity capacity, double value, double time) {
        double changed = value;
        for (Working effect : working(capacity, time)) {
            double amount = effect.changes().get(capacity);
            changed = capacity.adds() ? changed + amount : changed * amount;
        }
        return changed;
    }

    /** The first time after {@code time} at which something on its {@code capacity} ends; infinity when none does. */
    public final double changesAt(Capacity capacity, double time) {
        return working(time).stream().filter(each -> each.changes().containsKey(capacity))
                .mapToDouble(Working::end).min().orElse(Double.POSITIVE_INFINITY);
    }

    /** How many of {@code use} what works on it at {@code time} has left; 0 with nothing of the kind. */
    @SuppressWarnings("unused")
    public double left(Uses.Use use, double time) {
        return 0.0;
    }

    /** The levels that what it wears adds to {@code skill}; 0 for none. */
    @SuppressWarnings("unused")
    public double skillAdded(String skill) {
        return 0.0;
    }

    /**
     * The same entity with the attributes and skills it has at {@code time} by what works on it: to read a rule's
     * numbers from, never to store, or to ask again.
     */
    @SuppressWarnings("unused")
    public Entity affected(double time) {
        return (Entity) this;
    }

    /**
     * The same entity with {@code effect}, which begins at {@code time}, working on it, together with one of the kind.
     */
    @SuppressWarnings("unused")
    public Entity withEffect(TimedEffect effect, double time) {
        return (Entity) this;
    }

    /**
     * The same entity with {@code amount} of {@code use} spent at {@code time}, of what began first, and of what it
     * wears last; no more than it has.
     */
    @SuppressWarnings("unused")
    public Entity spent(Uses.Use use, double amount, double time) {
        return (Entity) this;
    }

    /** The same entity after a blow at {@code time} that it struck or that was struck at it, whether it hit or not. */
    @SuppressWarnings("unused")
    public Entity fought(double time) {
        return (Entity) this;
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
