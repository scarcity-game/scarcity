package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.Attributes;
import com.pessimisticit.scarcity.world.model.BloodColor;
import com.pessimisticit.scarcity.world.model.Body;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.mob.Species;
import java.util.Map;

/** The fire drake: a {@link Drake} of the {@link Reptile}. */
public final class FireDrake extends Drake implements Reptile {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "fire-drake";

    private static final Map<String, String> COLOURS = colours(
            "body", "#b8452a",
            "accent", "#f2a838",
            "detail", "#7a2a1a",
            "outline", "#1f0a06");

    /** For Jackson, and the blank {@link #defaults()} fills. */
    private FireDrake() {
        super(PROTOTYPE, "fire drake");
    }

    /** The prototype: every fire drake of the game is made from it. */
    public static Species defaults() {
        return skilled(made(new FireDrake(), new Profile(600_000.0, 1.5, 12.0, 0.8, 40.0,
                new Attributes(11.0, 9.0, 7.0, 5.0),
                FIGHTER, new Body(true), BloodColor.RED,
                naturalWeapon(7.0, new DamageTypes(0.5, 0.5, 0.0), 0.55, 1.2)),
                new Protection(8.0, 7.0, 5.0)),
                Map.entry("unarmed", 8.0),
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
