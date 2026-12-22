package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.Attributes;
import com.pessimisticit.scarcity.world.model.BloodColor;
import com.pessimisticit.scarcity.world.model.Body;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.mob.Species;
import java.util.Map;

/** The wildcat: a {@link Feline} of the {@link Beast}. */
public final class Wildcat extends Feline implements Beast {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "wildcat";

    private static final Map<String, String> COLOURS = colours(
            "body", "#a08258",
            "accent", "#c8b060",
            "detail", "#5a4228",
            "outline", "#1f170d");

    /** For Jackson, and the blank {@link #defaults()} fills. */
    private Wildcat() {
        super(PROTOTYPE, "wildcat");
    }

    /** The prototype: every wildcat of the game is made from it. */
    public static Species defaults() {
        return skilled(made(new Wildcat(), new Profile(5_000.0, 1.8, 10.0, 0.2, 5.0,
                new Attributes(1.6, 2.5, 9.0, 2.0),
                FIGHTER, new Body(true), BloodColor.RED,
                naturalWeapon(1.8, new DamageTypes(0.8, 0.2, 0.0), 0.2, 0.8)),
                new Protection(0.5, 0.3, 0.3)),
                Map.entry("unarmed", 3.0),
                Map.entry("dodging", 4.0));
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
