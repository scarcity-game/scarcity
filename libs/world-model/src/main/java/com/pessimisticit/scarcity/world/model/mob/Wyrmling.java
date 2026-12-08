package com.pessimisticit.scarcity.world.model.mob;

import com.pessimisticit.scarcity.world.model.Attributes;
import com.pessimisticit.scarcity.world.model.BloodColor;
import com.pessimisticit.scarcity.world.model.Body;
import java.util.Map;

/** The wyrmling: a {@link Dragon} of the {@link Reptile}. */
public final class Wyrmling extends Dragon implements Reptile {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "wyrmling";

    private static final Map<String, String> COLOURS = colours(
            "body", "#3f7a5a",
            "accent", "#e0c050",
            "detail", "#8a6a3a",
            "outline", "#0f1f16");

    /** For Jackson, and the blank {@link #defaults()} fills. */
    private Wyrmling() {
        super(PROTOTYPE, "wyrmling");
    }

    /** The prototype: every wyrmling of the game is made from it. */
    static Species defaults() {
        return made(new Wyrmling(), new Profile(15_000.0, 1.2, 10.0, 0.3, 9.0,
                new Attributes(2.5, 4.0, 6.0, 3.0),
                FIGHTER, new Body(true), BloodColor.RED));
    }

    @Override
    protected Map<String, String> colours() {
        return COLOURS;
    }
}
