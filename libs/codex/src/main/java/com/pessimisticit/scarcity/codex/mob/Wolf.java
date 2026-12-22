package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.Attributes;
import com.pessimisticit.scarcity.world.model.BloodColor;
import com.pessimisticit.scarcity.world.model.Body;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.mob.Species;
import java.util.Map;

/** The wolf: a {@link Canine} of the {@link Beast}. */
public final class Wolf extends Canine implements Beast {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "wolf";

    private static final Map<String, String> COLOURS = colours(
            "body", "#7a7a82",
            "accent", "#d0d0d8",
            "detail", "#4a4a52",
            "outline", "#141418");

    /** For Jackson, and the blank {@link #defaults()} fills. */
    private Wolf() {
        super(PROTOTYPE, "wolf");
    }

    /** The prototype: every wolf of the game is made from it. */
    public static Species defaults() {
        return skilled(made(new Wolf(), new Profile(40_000.0, 1.9, 12.0, 0.3, 10.0,
                new Attributes(3.0, 3.0, 8.0, 2.0),
                FIGHTER, new Body(true), BloodColor.RED,
                naturalWeapon(2.6, DamageTypes.PIERCING, 0.3, 0.9)),
                new Protection(0.8, 0.5, 0.5)),
                Map.entry("unarmed", 3.0),
                Map.entry("dodging", 3.0));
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
