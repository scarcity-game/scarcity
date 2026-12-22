package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.Attributes;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.mob.Species;
import java.util.Map;

/** The skeleton: a {@link Skeletal} of the {@link Undead}. */
public final class Skeleton extends Skeletal implements Undead {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "skeleton";

    private static final Map<String, String> COLOURS = colours(
            "body", "#d8d0bc",
            "accent", "#5fd0c0",
            "detail", "#8a8270",
            "outline", "#1d1a14");

    /** For Jackson, and the blank {@link #defaults()} fills. */
    private Skeleton() {
        super(PROTOTYPE, "skeleton");
    }

    /** The prototype: every skeleton of the game is made from it. */
    public static Species defaults() {
        return skilled(made(new Skeleton(), new Profile(9_000.0, 0.7, 10.0, 0.25, 6.0,
                new Attributes(1.5, 2.0, 4.0, 1.0),
                FIGHTER, null, null,
                naturalWeapon(1.5, DamageTypes.BLUDGEONING, 0.25, 1.0)),
                new Protection(1.0, 6.0, 0.0)),
                Map.entry("unarmed", 2.0),
                Map.entry("swords", 2.0),
                Map.entry("shields", 1.0));
    }

    @Override
    protected String intelligence() {
        return BRAWLER;
    }

    @Override
    protected Map<String, String> colours() {
        return COLOURS;
    }
}
