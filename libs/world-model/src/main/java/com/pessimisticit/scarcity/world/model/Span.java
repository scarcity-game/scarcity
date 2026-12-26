package com.pessimisticit.scarcity.world.model;

/**
 * How long an effect works: game times on a {@link TimedEffect}, seconds from its beginning on an
 * {@link EffectTemplate}. All but one may be absent.
 *
 * @param until when it ends, unless something ends it before; absent: once the creature is whole
 * @param least it works until then even when it is used up, or the creature is whole
 * @param renews a blow struck or taken makes it work for so many seconds more from then
 * @param most when it ends however often it is renewed; only with {@code renews}
 */
public record Span(Double until, Double least, Double renews, Double most) {

    public Span {
        Check.of("until").optionalFinite(until);
        Check.of("least").optionalFinite(least);
        Check.of("renews").optionalPositive(renews);
        Check.of("most").optionalFinite(most);
        if (until == null && least == null) {
            throw new IllegalArgumentException("until: required without least");
        }
        if ((renews == null) != (most == null)) {
            throw new IllegalArgumentException("most: goes with renews, or the effect could last for ever");
        }
    }

    /** So many seconds. */
    public static Span of(double seconds) {
        return new Span(seconds, null, null, null);
    }

    /** At most {@code seconds}, and at least {@code least} however soon it is used up. */
    public static Span between(double least, double seconds) {
        return new Span(seconds, least, null, null);
    }

    /** Until the creature is whole, and at least {@code least}. */
    public static Span untilWhole(double least) {
        return new Span(null, least, null, null);
    }

    /** Until {@code seconds} after the last blow, and at most {@code most}. */
    public static Span whileFighting(double seconds, double most) {
        return new Span(seconds, null, seconds, most);
    }

    /** All of it {@code seconds} later. */
    Span later(double seconds) {
        return new Span(until == null ? null : until + seconds, least == null ? null : least + seconds, renews,
                most == null ? null : most + seconds);
    }

    /** When it ends if nothing ends it before; infinity for one that lasts until the creature is whole. */
    double end() {
        return until == null ? Double.POSITIVE_INFINITY : until;
    }

    /** Whether {@code least} is still to come at {@code time}. */
    boolean mustGoOn(double time) {
        return least != null && time < least;
    }

    /** What is left of it once it is used up before {@code least}. */
    Span rest() {
        return of(least);
    }

    /** After a blow at {@code time}. */
    Span renewed(double time) {
        return renews == null ? this : new Span(Math.max(until, Math.min(most, time + renews)), least, renews, most);
    }

    /** This or {@code other}, whichever ends later. */
    Span longer(Span other) {
        return end() >= other.end() ? this : other;
    }
}
