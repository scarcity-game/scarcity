package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.Attributes;
import com.pessimisticit.scarcity.world.model.BloodColor;
import com.pessimisticit.scarcity.world.model.Body;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.mob.Species;
import java.util.Map;

/** The dire wolf: a {@link Canine} of the {@link Beast}. */
public final class DireWolf extends Canine implements Beast {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "dire-wolf";

    private static final Map<String, String> COLOURS = colours(
            "body", "#4a4a52",
            "accent", "#a8a8b8",
            "detail", "#2a2a32",
            "outline", "#0c0c10");

    /** For Jackson, and the blank {@link #defaults()} fills. */
    private DireWolf() {
        super(PROTOTYPE, "dire wolf");
    }

    /** The prototype: every dire wolf of the game is made from it. */
    public static Species defaults() {
        return skilled(made(new DireWolf(), new Profile(90_000.0, 2.0, 12.0, 0.4, 20.0,
                new Attributes(6.0, 5.5, 8.0, 2.0),
                FIGHTER, new Body(true), BloodColor.RED,
                naturalWeapon(3.4, new DamageTypes(0.1, 0.9, 0.0), 0.35, 0.9)),
                new Protection(2.0, 1.5, 1.2)),
                Map.entry("unarmed", 5.0),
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
