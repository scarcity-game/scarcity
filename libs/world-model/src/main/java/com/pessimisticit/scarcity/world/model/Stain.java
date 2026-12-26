package com.pessimisticit.scarcity.world.model;

import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;

/**
 * A mark on the floor or on a wall (docs/creatures.md, "Stains"): a fixed entity others stand on,
 * with no mass of its own, a {@code radius} for its size and {@code on}, the wall entity it is on
 * (null on the floor), {@code bloodColor}, the colour of the blood it is, and {@code direction}, the way
 * the blood flew, in radians from the x axis (absent on a stain from before it was kept). Blood ages
 * ({@link Ageable}) through three prototypes: {@link #BLOOD}, {@link #DRIED} and {@link #BLOODSTAIN}.
 */
@StoredResource
public final class Stain extends Fixed implements Ageable {

    /** Fresh blood's prototype, in {@link Prototypes}. */
    public static final String BLOOD = "blood";

    /** Dried blood's prototype. */
    public static final String DRIED = "dried-blood";

    /** What blood ends as, for good. */
    public static final String BLOODSTAIN = "bloodstain";

    /** Every stage, in order. */
    public static final List<String> STAGES = List.of(BLOOD, DRIED, BLOODSTAIN);

    private String on;

    private BloodColor bloodColor;

    private Double direction;

    /** For Jackson. */
    private Stain() {
    }

    /**
     * Where blood lands: at {@code position}, flown {@code direction} (radians from the x axis), on the wall entity
     * {@code wall} (null: the floor).
     */
    public record Landing(Position position, double direction, String wall) {
    }

    /**
     * A new stain of {@code prototype} (a stage) of {@code bloodColor} blood, of {@code radius}, as it landed
     * ({@code landing}).
     */
    public static Stain at(String prototype, BloodColor bloodColor, double radius, Landing landing) {
        Stain stain = (Stain) Prototypes.standard().get(prototype).copy();
        stain.on = landing.wall();
        stain.direction = landing.direction();
        stain.bloodColor = Check.of("bloodColor").required(bloodColor);
        stain.validate();
        return (Stain) stain.withPosition(landing.position()).withRadius(radius);
    }

    /** The wall entity it is on; null when it is on the floor. */
    public String on() {
        return on;
    }

    /** The colour of the blood it is; empty on a stain that isn't blood. */
    public Optional<BloodColor> bloodColor() {
        return Optional.ofNullable(bloodColor);
    }

    /** The way the blood flew, in radians from the x axis; empty on a stain from before it was kept. */
    public OptionalDouble direction() {
        return direction == null ? OptionalDouble.empty() : OptionalDouble.of(direction);
    }

    @Override
    public Entity atStage(String stage) {
        return withPrototype(stage);
    }

    @Override
    public boolean physical() {
        return false;
    }

    @Override
    protected void validate() {
        super.validate();
        if (!STAGES.contains(prototype())) {
            throw new IllegalArgumentException(
                    "prototype: a stain is one of " + STAGES + ", not '" + prototype() + "'");
        }
        on = on == null || on.isEmpty() ? null : ResourceKind.ENTITY.requireId(on);
    }
}
