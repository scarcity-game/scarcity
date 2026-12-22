package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.Attributes;
import com.pessimisticit.scarcity.world.model.BloodColor;
import com.pessimisticit.scarcity.world.model.Body;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.mob.Species;
import java.util.Map;

/** The giant lizard: a {@link Lizard} of the {@link Reptile}. */
public final class GiantLizard extends Lizard implements Reptile {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "giant-lizard";

    private static final Map<String, String> COLOURS = colours(
            "body", "#6a8a3a",
            "accent", "#c8d860",
            "detail", "#44602a",
            "outline", "#101a08");

    /** For Jackson, and the blank {@link #defaults()} fills. */
    private GiantLizard() {
        super(PROTOTYPE, "giant lizard");
    }

    /** The prototype: every giant lizard of the game is made from it. */
    public static Species defaults() {
        return skilled(made(new GiantLizard(), new Profile(25_000.0, 1.0, 8.0, 0.3, 12.0,
                new Attributes(3.0, 3.5, 4.0, 1.0),
                FIGHTER, new Body(true), BloodColor.RED,
                naturalWeapon(2.2, new DamageTypes(0.2, 0.8, 0.0), 0.25, 1.1)),
                new Protection(2.5, 2.0, 1.5)),
                Map.entry("unarmed", 3.0),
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
