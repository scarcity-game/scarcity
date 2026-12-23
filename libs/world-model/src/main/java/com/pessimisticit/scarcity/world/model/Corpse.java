package com.pessimisticit.scarcity.world.model;

import java.util.List;

/**
 * What a creature leaves when it dies (docs/resources.md, "Corpses"): a fixed entity others stand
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
        Body body = Check.required(dead.body(), "body");
        Corpse corpse = (Corpse) Prototypes.get(FRESH).copy();
        corpse.of = dead.prototype();
        corpse.bones = body.bones();
        corpse.validate();
        return (Corpse) corpse.withName(named(FRESH, dead.name()))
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
        return Appearances.of(of).orElseGet(() -> Prototypes.get(of).appearance());
    }

    @Override
    public String nextStage(String into) {
        return BONES.equals(into) && !bones ? null : into;
    }

    /** At {@code stage}, and named for it: "goblin corpse", "rotten goblin corpse", "goblin bones". */
    @Override
    public Entity atStage(String stage) {
        String creature = creatureName();
        return withPrototype(stage).withName(named(stage, creature));
    }

    private static String named(String stage, String creature) {
        return switch (stage) {
            case ROTTEN -> "rotten " + creature + " corpse";
            case BONES -> creature + " bones";
            default -> creature + " corpse";
        };
    }

    /** The dead creature's name, from this stage's name. */
    private String creatureName() {
        String stageName = name();
        return switch (prototype()) {
            case ROTTEN -> strip(strip(stageName, "rotten ", true), " corpse", false);
            case BONES -> strip(stageName, " bones", false);
            default -> strip(stageName, " corpse", false);
        };
    }

    private static String strip(String text, String part, boolean prefix) {
        if (prefix) {
            return text.startsWith(part) ? text.substring(part.length()) : text;
        }
        return text.endsWith(part) ? text.substring(0, text.length() - part.length()) : text;
    }

    @Override
    protected void validate() {
        super.validate();
        if (!STAGES.contains(prototype())) {
            throw new IllegalArgumentException("prototype: a corpse is one of " + STAGES + ", not '" + prototype() + "'");
        }
        of = of == null || of.isEmpty() ? null : of;
    }
}
