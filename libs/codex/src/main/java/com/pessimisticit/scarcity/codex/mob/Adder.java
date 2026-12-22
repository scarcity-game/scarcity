package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.Attributes;
import com.pessimisticit.scarcity.world.model.BloodColor;
import com.pessimisticit.scarcity.world.model.Body;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.mob.Species;
import java.util.Map;

/** The adder: a {@link Serpent} of the {@link Reptile}. */
public final class Adder extends Serpent implements Reptile {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "adder";

    private static final Map<String, String> COLOURS = colours(
            "body", "#7a6a3a",
            "accent", "#2a2418",
            "detail", "#c9b878",
            "outline", "#1a1810");

    /** For Jackson, and the blank {@link #defaults()} fills. */
    private Adder() {
        super(PROTOTYPE, "adder");
    }

    /** The prototype: every adder of the game is made from it. */
    public static Species defaults() {
        return skilled(made(new Adder(), new Profile(600.0, 1.0, 8.0, 0.1, 3.0,
                new Attributes(1.3, 1.5, 7.0, 1.0),
                FIGHTER, new Body(true), BloodColor.RED,
                naturalWeapon(1.1, DamageTypes.PIERCING, 0.15, 0.9)),
                new Protection(0.5, 0.3, 0.2)),
                Map.entry("unarmed", 3.0),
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
