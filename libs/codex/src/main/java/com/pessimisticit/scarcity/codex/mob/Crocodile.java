package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.Attributes;
import com.pessimisticit.scarcity.world.model.BloodColor;
import com.pessimisticit.scarcity.world.model.Body;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.mob.Species;
import java.util.Map;

/** The crocodile: a {@link Lizard} of the {@link Reptile}. */
public final class Crocodile extends Lizard implements Reptile {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "crocodile";

    private static final Map<String, String> COLOURS = colours(
            "body", "#4a6a4a",
            "accent", "#c8d8a0",
            "detail", "#2e4430",
            "outline", "#0c140c");

    /** For Jackson, and the blank {@link #defaults()} fills. */
    private Crocodile() {
        super(PROTOTYPE, "crocodile");
    }

    /** The prototype: every crocodile of the game is made from it. */
    public static Species defaults() {
        return skilled(made(new Crocodile(), new Profile(250_000.0, 0.9, 8.0, 0.55, 26.0,
                new Attributes(7.0, 7.0, 3.0, 1.0),
                FIGHTER, new Body(true), BloodColor.RED,
                naturalWeapon(5.0, new DamageTypes(0.0, 0.8, 0.2), 0.4, 1.5)),
                new Protection(5.0, 4.0, 3.0)),
                Map.entry("unarmed", 5.0),
                Map.entry("dodging", 1.0));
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
