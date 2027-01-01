package com.pessimisticit.scarcity.world.model;

import java.util.ArrayList;
import java.util.List;
import java.util.OptionalDouble;

/**
 * A thing that is there for the look of a place (docs/areas.md, "Scenery"): a lamp on a wall, lichen on the ground, a
 * statue. What it does is its prototype's: {@code overlap} says whether others stand on it, {@code opaque} whether it
 * hides what is behind it, and {@code mounted} whether it belongs on a wall's face. {@code direction} is the way it
 * points, in radians from the x axis: a mounted one away from its wall; absent on one that stands upright.
 */
@StoredResource
public final class Scenery extends Fixed {

    /** The prototype of a lamp on a wall, in {@link Prototypes}. */
    public static final String WALL_LAMP = "wall-lamp";

    /** The prototype of a torch in an iron ring on a wall. */
    public static final String WALL_TORCH = "wall-torch";

    /** The prototype of candles on iron arms on a wall. */
    public static final String CANDLES = "candles";

    /** The prototype of faintly glowing slime that clings to a wall's edge. It is no ooze (the creature). */
    public static final String GLOWING_OOZE = "glowing-ooze";

    /** The prototype of a miner's lantern on a hook. */
    public static final String LANTERN = "lantern";

    /** The prototype of glow worms hanging from a wall. */
    public static final String GLOW_WORMS = "glow-worms";

    /** The prototype of a skull with a candle stub on it, on a ledge of a wall. */
    public static final String SKULL_CANDLE = "skull-candle";

    /** The prototype of a cold magic light on a wall. */
    public static final String WITCH_LIGHT = "witch-light";

    /** The prototype of lichen on the ground. */
    public static final String LICHEN = "lichen";

    /** The prototype of a statue, which nothing sees past or walks through. */
    public static final String STATUE = "statue";

    /** The prototype of a gravestone, which nothing walks through; one sees over it. */
    public static final String GRAVESTONE = "gravestone";

    /** The prototype of a stalagmite, as solid as a gravestone. */
    public static final String STALAGMITE = "stalagmite";

    /** The prototype of a brazier, as solid as a gravestone. It burns nobody. */
    public static final String BRAZIER = "brazier";

    /** The prototype of a banner on a wall. */
    public static final String BANNER = "banner";

    /** The prototype of reeds on the ground, which one walks through and sees through. */
    public static final String REEDS = "reeds";

    /** The prototype of a tree, which grows without light; as solid as a statue. */
    public static final String TREE = "tree";

    /** The prototype of a mushroom as high as one's waist, as solid as a gravestone. */
    public static final String GIANT_MUSHROOM = "giant-mushroom";

    /** The prototype of a case of books, as solid as a statue. */
    public static final String BOOKCASE = "bookcase";

    /** The prototype of a steaming pool, which one wades through. */
    public static final String HOT_POOL = "hot-pool";

    /** The prototype of a pool of lava, crusted over: it burns nobody. */
    public static final String LAVA = "lava";

    /** The prototype of a cart of ore, as solid as a gravestone. */
    public static final String ORE_CART = "ore-cart";

    /** The prototype of a sarcophagus, as solid as a gravestone. */
    public static final String SARCOPHAGUS = "sarcophagus";

    /** The prototype of an old stain on the ground, of nobody knows what. */
    public static final String FLOOR_STAIN = "floor-stain";

    /** The prototype of mould on the ground. */
    public static final String MOULD = "mould";

    /** The prototype of a scorch mark on the ground. */
    public static final String SCORCH = "scorch";

    /** The prototype of scuff marks on the ground. */
    public static final String SCUFFS = "scuffs";

    /** The prototype of a crack in the ground. */
    public static final String FLOOR_CRACK = "floor-crack";

    /** The prototype of weeds that grow without light. */
    public static final String WEEDS = "weeds";

    /** The prototype of a fern that grows without light. */
    public static final String FERN = "fern";

    /** The prototype of a puddle, which one walks through. */
    public static final String PUDDLE = "puddle";

    /** The prototype of loose pebbles, which nobody can pick up. */
    public static final String PEBBLES = "pebbles";

    /** The prototype of a gargoyle on a wall. It is stone. */
    public static final String GARGOYLE = "gargoyle";

    /** The prototype of a small altar in a wall. Nobody hears prayers at it. */
    public static final String WALL_ALTAR = "wall-altar";

    /** The prototype of a crack in a wall. It is no weaker there. */
    public static final String WALL_CRACK = "wall-crack";

    /** The prototype of a damp, mouldy patch on a wall. */
    public static final String DAMP = "damp";

    /** The prototype of ivy on a wall. */
    public static final String IVY = "ivy";

    /** The prototype of the altar in the middle of a cave's patch of worked floor. Nobody hears prayers at it. */
    public static final String ALTAR = "altar";

    /** The prototype of an iron stand of candles, as solid as a brazier. */
    public static final String CANDLE_STAND = "candle-stand";

    /** The prototype of a cloth hung from a pole that stands on the floor, as solid as a brazier. */
    public static final String STANDARD = "standard";

    /** The prototype of bowls of offerings on the floor, which one walks over. */
    public static final String OFFERING_BOWL = "offering-bowl";

    /** The prototype of a stone worn hollow by knees, which one walks over. */
    public static final String KNEELING_STONE = "kneeling-stone";

    /** The prototype of a fortress's bunk, as solid as a brazier. */
    public static final String BUNK = "bunk";

    /** The prototype of a rack of weapons and shields, which nobody can take. */
    public static final String WEAPON_RACK = "weapon-rack";

    /** The prototype of a barrel, as solid as a brazier. */
    public static final String BARREL = "barrel";

    /** The prototype of a crate, as solid as a brazier. */
    public static final String CRATE = "crate";

    /** The prototype of a long table with its benches. */
    public static final String TABLE = "table";

    /** The prototype of a tapestry on a wall. */
    public static final String TAPESTRY = "tapestry";

    /** The corners of the outline an opaque one hides things with, on the circle it is. */
    private static final int CORNERS = 8;

    private Boolean opaque;

    private Boolean mounted;

    private Double direction;

    /** For Jackson. */
    private Scenery() {
    }

    /**
     * The prototype called {@code name}.
     *
     * @throws IllegalArgumentException if it is no scenery
     */
    public static Scenery of(String name) {
        if (Prototypes.standard().get(name) instanceof Scenery scenery) {
            return scenery;
        }
        throw new IllegalArgumentException("scenery: " + name + " is none");
    }

    /** Whether it belongs on a wall's face, not on the floor. */
    public boolean mounted() {
        return Boolean.TRUE.equals(mounted);
    }

    /** The way it points, in radians from the x axis; empty on one that stands upright. */
    public OptionalDouble direction() {
        return direction == null ? OptionalDouble.empty() : OptionalDouble.of(direction);
    }

    /** The same scenery pointing {@code newDirection}. */
    public Scenery pointing(double newDirection) {
        Scenery turned = (Scenery) copy();
        turned.direction = Check.of("direction").finite(newDirection);
        return turned;
    }

    @Override
    public Shape.Polygon hides() {
        if (!Boolean.TRUE.equals(opaque)) {
            return null;
        }
        List<Position> corners = new ArrayList<>(CORNERS);
        for (int corner = 0; corner < CORNERS; corner++) {
            double angle = 2 * Math.PI * corner / CORNERS;
            corners.add(position().toward(angle, radius()));
        }
        return new Shape.Polygon(corners);
    }

    /** One that is a mark, which others stand on, has no mass of its own. */
    @Override
    public boolean physical() {
        return !overlap();
    }

    @Override
    protected void validate() {
        super.validate();
        opaque = Boolean.TRUE.equals(opaque) ? opaque : null;
        mounted = Boolean.TRUE.equals(mounted) ? mounted : null;
        if (opaque != null && overlap()) {
            throw new IllegalArgumentException("opaque: only a solid thing hides what is behind it");
        }
    }
}
