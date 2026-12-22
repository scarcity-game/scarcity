package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.Attributes;
import com.pessimisticit.scarcity.world.model.BloodColor;
import com.pessimisticit.scarcity.world.model.Body;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.mob.Species;
import java.util.Map;

/** The eagle: a {@link Bird} of the {@link Winged}. */
public final class Eagle extends Bird implements Winged {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "eagle";

    private static final Map<String, String> COLOURS = colours(
            "body", "#7a5a3a",
            "accent", "#f0e0b0",
            "detail", "#4a3624",
            "outline", "#18100a");

    /** For Jackson, and the blank {@link #defaults()} fills. */
    private Eagle() {
        super(PROTOTYPE, "eagle");
    }

    /** The prototype: every eagle of the game is made from it. */
    public static Species defaults() {
        return skilled(made(new Eagle(), new Profile(6_000.0, 2.5, 16.0, 0.15, 8.0,
                new Attributes(3.0, 2.0, 10.0, 2.0),
                FIGHTER, new Body(true), BloodColor.RED,
                naturalWeapon(2.4, new DamageTypes(0.5, 0.5, 0.0), 0.15, 0.8))),
                Map.entry("unarmed", 4.0),
                Map.entry("dodging", 5.0));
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
