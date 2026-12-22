package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.Attributes;
import com.pessimisticit.scarcity.world.model.BloodColor;
import com.pessimisticit.scarcity.world.model.Body;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.mob.Species;
import java.util.Map;

/** The giant newt: a {@link Lizard} of the {@link Reptile}. */
public final class GiantNewt extends Lizard implements Reptile {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "giant-newt";

    private static final Map<String, String> COLOURS = colours(
            "body", "#d0742e",
            "accent", "#e8d24a",
            "detail", "#4a5a30",
            "outline", "#1b1c10");

    /** For Jackson, and the blank {@link #defaults()} fills. */
    private GiantNewt() {
        super(PROTOTYPE, "giant newt");
    }

    /** The prototype: every giant newt of the game is made from it. */
    public static Species defaults() {
        return skilled(made(new GiantNewt(), new Profile(2_000.0, 0.9, 8.0, 0.15, 4.0,
                new Attributes(1.2, 1.5, 5.0, 1.0),
                FIGHTER, new Body(true), BloodColor.RED,
                naturalWeapon(1.1, DamageTypes.PIERCING, 0.2, 1.0)),
                new Protection(0.5, 0.3, 0.2)),
                Map.entry("unarmed", 1.0),
                Map.entry("dodging", 1.0));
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
