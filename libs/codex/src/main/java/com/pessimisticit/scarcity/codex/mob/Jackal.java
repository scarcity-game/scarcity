package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.Attributes;
import com.pessimisticit.scarcity.world.model.BloodColor;
import com.pessimisticit.scarcity.world.model.Body;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.mob.Species;
import java.util.Map;

/** The jackal: a {@link Canine} of the {@link Beast}. */
public final class Jackal extends Canine implements Beast {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "jackal";

    private static final Map<String, String> COLOURS = colours(
            "body", "#b89a5a",
            "accent", "#e8d8a0",
            "detail", "#6a5430",
            "outline", "#1c1608");

    /** For Jackson, and the blank {@link #defaults()} fills. */
    private Jackal() {
        super(PROTOTYPE, "jackal");
    }

    /** The prototype: every jackal of the game is made from it. */
    public static Species defaults() {
        return skilled(made(new Jackal(), new Profile(10_000.0, 1.7, 10.0, 0.2, 5.0,
                new Attributes(1.0, 1.5, 6.0, 1.0),
                FIGHTER, new Body(true), BloodColor.RED,
                naturalWeapon(1.5, DamageTypes.PIERCING, 0.2, 0.9)),
                new Protection(0.3, 0.2, 0.2)),
                Map.entry("unarmed", 2.0),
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
