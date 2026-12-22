package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.Attributes;
import com.pessimisticit.scarcity.world.model.BloodColor;
import com.pessimisticit.scarcity.world.model.Body;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.mob.Species;
import java.util.Map;

/** The cave drake: a {@link Drake} of the {@link Reptile}. */
public final class CaveDrake extends Drake implements Reptile {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "cave-drake";

    private static final Map<String, String> COLOURS = colours(
            "body", "#5a6a7a",
            "accent", "#c8d8e8",
            "detail", "#3a4654",
            "outline", "#10141a");

    /** For Jackson, and the blank {@link #defaults()} fills. */
    private CaveDrake() {
        super(PROTOTYPE, "cave drake");
    }

    /** The prototype: every cave drake of the game is made from it. */
    public static Species defaults() {
        return skilled(made(new CaveDrake(), new Profile(300_000.0, 1.3, 10.0, 0.6, 28.0,
                new Attributes(7.5, 6.5, 6.0, 4.0),
                FIGHTER, new Body(true), BloodColor.RED,
                naturalWeapon(5.0, new DamageTypes(0.4, 0.6, 0.0), 0.45, 1.2)),
                new Protection(6.0, 5.0, 3.0)),
                Map.entry("unarmed", 6.0),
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
