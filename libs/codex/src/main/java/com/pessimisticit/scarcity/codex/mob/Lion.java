package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.Attributes;
import com.pessimisticit.scarcity.world.model.BloodColor;
import com.pessimisticit.scarcity.world.model.Body;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.mob.Species;
import java.util.Map;

/** The lion: a {@link Feline} of the {@link Beast}. */
public final class Lion extends Feline implements Beast {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "lion";

    private static final Map<String, String> COLOURS = colours(
            "body", "#c8a050",
            "accent", "#f0d888",
            "detail", "#8a6a30",
            "outline", "#201808");

    /** For Jackson, and the blank {@link #defaults()} fills. */
    private Lion() {
        super(PROTOTYPE, "lion");
    }

    /** The prototype: every lion of the game is made from it. */
    public static Species defaults() {
        return skilled(made(new Lion(), new Profile(180_000.0, 2.0, 12.0, 0.45, 26.0,
                new Attributes(8.0, 8.0, 8.0, 2.0),
                FIGHTER, new Body(true), BloodColor.RED,
                naturalWeapon(4.8, new DamageTypes(0.6, 0.4, 0.0), 0.4, 1.0)),
                new Protection(2.5, 2.0, 2.0)),
                Map.entry("unarmed", 7.0),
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
