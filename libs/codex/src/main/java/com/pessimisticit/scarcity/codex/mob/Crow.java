package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.Attributes;
import com.pessimisticit.scarcity.world.model.BloodColor;
import com.pessimisticit.scarcity.world.model.Body;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.mob.Species;
import java.util.Map;

/** The crow: a {@link Bird} of the {@link Winged}. */
public final class Crow extends Bird implements Winged {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "crow";

    private static final Map<String, String> COLOURS = colours(
            "body", "#5a5a66",
            "accent", "#c9a040",
            "detail", "#2c2c34",
            "outline", "#0e0e12");

    /** For Jackson, and the blank {@link #defaults()} fills. */
    private Crow() {
        super(PROTOTYPE, "crow");
    }

    /** The prototype: every crow of the game is made from it. */
    public static Species defaults() {
        return skilled(made(new Crow(), new Profile(500.0, 2.2, 12.0, 0.1, 2.0,
                new Attributes(1.0, 0.8, 9.0, 2.0),
                FIGHTER, new Body(true), BloodColor.RED,
                naturalWeapon(0.65, DamageTypes.PIERCING, 0.15, 0.8))),
                Map.entry("unarmed", 1.0),
                Map.entry("dodging", 3.0));
    }

    @Override
    protected String intelligence() {
        return GRAZER;
    }

    @Override
    protected Map<String, String> colours() {
        return COLOURS;
    }
}
