package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.Attributes;
import com.pessimisticit.scarcity.world.model.BloodColor;
import com.pessimisticit.scarcity.world.model.Body;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.mob.Species;
import java.util.Map;

/** The cave bat: a {@link Bat} of the {@link Winged}. */
public final class CaveBat extends Bat implements Winged {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "cave-bat";

    private static final Map<String, String> COLOURS = colours(
            "body", "#6e5a4c",
            "accent", "#d05a44",
            "detail", "#5e4a6e",
            "outline", "#120e0c");

    /** For Jackson, and the blank {@link #defaults()} fills. */
    private CaveBat() {
        super(PROTOTYPE, "cave bat");
    }

    /** The prototype: every cave bat of the game is made from it. */
    public static Species defaults() {
        return skilled(made(new CaveBat(), new Profile(60.0, 2.5, 10.0, 0.07, 2.0,
                new Attributes(1.0, 0.8, 10.0, 1.0),
                FIGHTER, new Body(true), BloodColor.RED,
                naturalWeapon(0.65, DamageTypes.PIERCING, 0.1, 0.8))),
                Map.entry("unarmed", 1.0),
                Map.entry("dodging", 4.0));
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
