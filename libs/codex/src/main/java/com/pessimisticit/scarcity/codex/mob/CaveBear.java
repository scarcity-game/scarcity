package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.Attributes;
import com.pessimisticit.scarcity.world.model.BloodColor;
import com.pessimisticit.scarcity.world.model.Body;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.mob.Species;
import java.util.Map;

/** The cave bear: a {@link Bear} of the {@link Beast}. */
public final class CaveBear extends Bear implements Beast {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "cave-bear";

    private static final Map<String, String> COLOURS = colours(
            "body", "#8a8478",
            "accent", "#e0d8c0",
            "detail", "#524e46",
            "outline", "#181612");

    /** For Jackson, and the blank {@link #defaults()} fills. */
    private CaveBear() {
        super(PROTOTYPE, "cave bear");
    }

    /** The prototype: every cave bear of the game is made from it. */
    public static Species defaults() {
        return skilled(made(new CaveBear(), new Profile(500_000.0, 1.4, 10.0, 0.65, 35.0,
                new Attributes(9.5, 11.0, 5.0, 2.0),
                FIGHTER, new Body(true), BloodColor.RED,
                naturalWeapon(6.0, new DamageTypes(0.8, 0.1, 0.1), 0.4, 1.2)),
                new Protection(4.5, 3.5, 3.5)),
                Map.entry("unarmed", 8.0),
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
