package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.Attributes;
import com.pessimisticit.scarcity.world.model.BloodColor;
import com.pessimisticit.scarcity.world.model.Body;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.mob.Species;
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
    public static Species defaults() {
        return skilled(made(new Wyrmling(), new Profile(15_000.0, 1.2, 10.0, 0.3, 9.0,
                new Attributes(2.5, 4.0, 6.0, 3.0),
                FIGHTER, new Body(true), BloodColor.RED,
                naturalWeapon(2.4, new DamageTypes(0.4, 0.6, 0.0), 0.35, 1.0)),
                new Protection(4.0, 3.0, 2.0)),
                Map.entry("unarmed", 4.0),
                Map.entry("dodging", 2.0));
    }

    @Override
    protected String intelligence() {
        return PREDATOR;
    }

    @Override
    protected Map<String, String> colours() {
        return COLOURS;
    }
}
