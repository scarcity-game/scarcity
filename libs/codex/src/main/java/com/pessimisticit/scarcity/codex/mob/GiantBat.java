package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.Attributes;
import com.pessimisticit.scarcity.world.model.BloodColor;
import com.pessimisticit.scarcity.world.model.Body;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.mob.Species;
import java.util.Map;

/** The giant bat: a {@link Bat} of the {@link Winged}. */
public final class GiantBat extends Bat implements Winged {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "giant-bat";

    private static final Map<String, String> COLOURS = colours(
            "body", "#5a4a6a",
            "accent", "#c8a8e0",
            "detail", "#352c40",
            "outline", "#0e0a12");

    /** For Jackson, and the blank {@link #defaults()} fills. */
    private GiantBat() {
        super(PROTOTYPE, "giant bat");
    }

    /** The prototype: every giant bat of the game is made from it. */
    public static Species defaults() {
        return skilled(made(new GiantBat(), new Profile(15_000.0, 2.5, 12.0, 0.25, 11.0,
                new Attributes(3.5, 2.5, 9.0, 1.0),
                FIGHTER, new Body(true), BloodColor.RED,
                naturalWeapon(2.4, DamageTypes.PIERCING, 0.15, 0.8))),
                Map.entry("unarmed", 3.0),
                Map.entry("dodging", 5.0));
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
