package com.pessimisticit.scarcity.world.model;

import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;

/**
 * A mark on the floor or on a wall (docs/resources.md, "Stains"): a fixed entity others stand on,
 * with no mass of its own, a {@code radius} for its size and {@code on}, the wall entity it is on
 * (null on the floor), {@code bloodColor}, the colour of the blood it is, and {@code direction}, the way
 * the blood flew, in radians from the x axis (absent on a stain from before it was kept). Blood ages ({@link Ageable}) through three prototypes: {@link #BLOOD},
 * {@link #DRIED} and {@link #BLOODSTAIN}.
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
     * A new stain of {@code prototype} (a stage) of {@code bloodColor} blood at {@code position}, of
     * {@code radius}, flown {@code direction} (radians from the x axis), on the wall {@code wall} (null: the
     * floor).
     */
    public static Stain at(
            String prototype, BloodColor bloodColor, Position position, double radius, double direction, String wall) {
        Stain stain = (Stain) Prototypes.get(prototype).copy();
        stain.on = wall;
        stain.direction = direction;
        stain.bloodColor = Check.required(bloodColor, "bloodColor");
        stain.validate();
        return (Stain) stain.withPosition(position).withRadius(radius);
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
            throw new IllegalArgumentException("prototype: a stain is one of " + STAGES + ", not '" + prototype() + "'");
        }
        on = on == null || on.isEmpty() ? null : Ids.require(ResourceKind.ENTITY.prefix(), on);
    }
}
