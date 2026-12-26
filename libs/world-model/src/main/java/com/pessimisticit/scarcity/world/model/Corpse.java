package com.pessimisticit.scarcity.world.model;

import java.util.List;

/**
 * What a creature leaves when it dies (docs/creatures.md, "Corpses"): a fixed entity others stand
 * on, at its position, with its {@code radius} and {@code mass}, and {@code of}, the dead creature's
 * prototype, whose appearance it has: a client draws it from that. It ages ({@link Ageable}) through three prototypes:
 * {@link #FRESH} ({@code corpse}), {@link #ROTTEN} and {@link #BONES}. {@code bones} says whether the
 * creature had any; a rotten corpse without them is gone instead of becoming bones.
 */
@StoredResource
public final class Corpse extends Fixed implements Ageable {

    /** A fresh corpse's prototype, in {@link Prototypes}. */
    public static final String FRESH = "corpse";

    /** A rotten corpse's prototype. */
    public static final String ROTTEN = "rotten-corpse";

    /** The prototype of what is left of a corpse with bones. */
    public static final String BONES = "bones";

    /** Every stage, in order. */
    public static final List<String> STAGES = List.of(FRESH, ROTTEN, BONES);

    private String of;

    private boolean bones;

    /** For Jackson. */
    private Corpse() {
    }

    /**
     * The fresh corpse of {@code dead}, which has a {@link Body}: at its position, with its radius and
     * mass, named after it ("goblin corpse"). It has no id yet.
     */
    public static Corpse of(Creature dead) {
        Body body = Check.of("body").required(dead.body());
        Corpse corpse = (Corpse) Prototypes.standard().get(FRESH).copy();
        corpse.of = dead.prototype();
        corpse.bones = body.bones();
        corpse.validate();
        return (Corpse) corpse.withName(Stage.FRESH.named(dead.name()))
                .withPosition(dead.position())
                .withRadius(dead.radius())
                .withMass(dead.mass());
    }

    /** The prototype of the creature this was. */
    public String of() {
        return of;
    }

    /** Whether the creature had bones. */
    public boolean bones() {
        return bones;
    }

    /**
     * The appearance of the creature this was, which a client draws its remains from; null when it has none. A
     * character's is its race's, which has an appearance and no prototype.
     */
    @Override
    public Appearance appearance() {
        if (of == null) {
            return null;
        }
        return Appearances.standard().of(of).orElseGet(() -> Prototypes.standard().get(of).appearance());
    }

    @Override
    public String nextStage(String into) {
        return BONES.equals(into) && !bones ? null : into;
    }

    /** At {@code stage}, and named for it: "goblin corpse", "rotten goblin corpse", "goblin bones". */
    @Override
    public Entity atStage(String stage) {
        String creature = Stage.of(prototype()).creature(name());
        return withPrototype(stage).withName(Stage.of(stage).named(creature));
    }

    /** How each stage's name is made from the dead creature's. */
    private enum Stage {
        FRESH(Corpse.FRESH, "", " corpse"),
        ROTTEN(Corpse.ROTTEN, "rotten ", " corpse"),
        BONES(Corpse.BONES, "", " bones");

        private final String prototype;
        private final String prefix;
        private final String suffix;

        Stage(String prototype, String prefix, String suffix) {
            this.prototype = prototype;
            this.prefix = prefix;
            this.suffix = suffix;
        }

        /** The stage of {@code prototype}; {@link #FRESH} for one that is no stage, which {@code validate} refuses. */
        static Stage of(String prototype) {
            for (Stage stage : values()) {
                if (stage.prototype.equals(prototype)) {
                    return stage;
                }
            }
            return FRESH;
        }

        String named(String creature) {
            return prefix + creature + suffix;
        }

        /** The dead creature's name, from this stage's name. */
        String creature(String stageName) {
            String unprefixed = stageName.startsWith(prefix) ? stageName.substring(prefix.length()) : stageName;
            return unprefixed.endsWith(suffix)
                    ? unprefixed.substring(0, unprefixed.length() - suffix.length())
                    : unprefixed;
        }
    }

    @Override
    protected void validate() {
        super.validate();
        if (!STAGES.contains(prototype())) {
            throw new IllegalArgumentException(
                    "prototype: a corpse is one of " + STAGES + ", not '" + prototype() + "'");
        }
        of = of == null || of.isEmpty() ? null : of;
    }
}
