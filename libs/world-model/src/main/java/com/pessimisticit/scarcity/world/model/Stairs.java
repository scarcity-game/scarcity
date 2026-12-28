package com.pessimisticit.scarcity.world.model;

import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * Stairs (docs/areas.md, "Stairs"): two prototypes of one class, {@link #DOWN}
 * ({@code stairs-down}) and {@link #UP} ({@code stairs-up}), so which way they
 * lead is the prototype. {@code to} is the id of the paired stairs entity on
 * the other level. Null (absent in JSON) means that level doesn't exist yet;
 * stairs down make it the first time someone takes them, and stairs up with no
 * {@code to} lead nowhere (there is no level above depth 0). The pair leads
 * back by its own {@code to}, so there is no {@code from}.
 */
@StoredResource
public final class Stairs extends Fixed {

    /** The prototype of stairs down, in {@link Prototypes}. */
    public static final String DOWN = "stairs-down";

    /** The prototype of stairs up, in {@link Prototypes}. */
    public static final String UP = "stairs-up";

    private String to;

    private String toArea;

    private String leadsTo;

    private String branch;

    private Taken taken;

    /**
     * Who took the stairs last: the trail a mob follows (docs/actions.md, "Pursuit").
     *
     * @param entity the player or npc that left by them
     * @param side its side ({@link Entity#side}); null for none
     * @param at the area's time when it left
     */
    public record Taken(@JsonProperty(required = true) String entity, String side,
            @JsonProperty(required = true) double at) {
        public Taken {
            ResourceKind.ENTITY.requireId(entity);
            Check.of("taken.at").nonNegative(at);
        }
    }

    /** For Jackson. */
    private Stairs() {
    }

    /** Stairs down with the prototype's defaults, leading nowhere until someone takes them. */
    public static Stairs down(String name) {
        return (Stairs) Prototypes.standard().get(DOWN).withName(name);
    }

    /** Stairs up with the prototype's defaults, leading nowhere until linked with {@link #withTo}. */
    public static Stairs up(String name) {
        return (Stairs) Prototypes.standard().get(UP).withName(name);
    }

    public String to() {
        return to;
    }

    /** The area that holds the paired stairs {@link #to}; null when they lead nowhere yet. */
    public String toArea() {
        return toArea;
    }

    /**
     * The name of the place they lead to ({@link Area#name}), known before it is made; null for stairs up that lead
     * nowhere, and for those made before stairs said.
     */
    public String leadsTo() {
        return leadsTo;
    }

    /** The same stairs, saying they lead to {@code place}. */
    public Stairs withLeadsTo(String place) {
        Stairs copy = copy();
        copy.leadsTo = place;
        copy.validate();
        return copy;
    }

    /**
     * The name of the branch they lead down into ({@link Area#branch}), when it is not the one their own area is in;
     * null: it is.
     */
    public String branch() {
        return branch;
    }

    /** The same stairs, the entrance of the wing {@code name}, whose first area is called {@code place}. */
    public Stairs into(String name, String place) {
        Stairs copy = withLeadsTo(place);
        copy.branch = name;
        return copy;
    }

    /** The player or npc that left by these stairs last, until it is back in this area; null when there is none. */
    public Taken taken() {
        return taken;
    }

    /** The same stairs, taken last by {@code trail}'s entity; null for no trail. */
    public Stairs withTaken(Taken trail) {
        Stairs copy = copy();
        copy.taken = trail;
        copy.validate();
        return copy;
    }

    /** Whether these are stairs down (else up). */
    public boolean leadsDown() {
        return DOWN.equals(prototype());
    }

    /** Whether they lead down to an area that isn't made yet. */
    public boolean unmade() {
        return leadsDown() && to == null;
    }

    @Override
    protected void validate() {
        super.validate();
        if (!DOWN.equals(prototype()) && !UP.equals(prototype())) {
            throw new IllegalArgumentException(
                    "prototype: stairs are '" + DOWN + "' or '" + UP + "', got " + prototype());
        }
        to = to == null || to.isEmpty() ? null : to;
        toArea = toArea == null || toArea.isEmpty() ? null : toArea;
        if ((to == null) != (toArea == null)) {
            throw new IllegalArgumentException("to, toArea: both are set or neither, got " + to + ", " + toArea);
        }
        if (to != null) {
            ResourceKind.ENTITY.requireId(to);
            ResourceKind.AREA.requireId(toArea);
        }
    }

    /**
     * The same stairs leading to {@code destination}, the paired stairs' entity id, in {@code area};
     * both null means no level there yet.
     */
    public Stairs withTo(String destination, String area) {
        Stairs copy = copy();
        copy.to = destination;
        copy.toArea = area;
        copy.validate();
        return copy;
    }
}
