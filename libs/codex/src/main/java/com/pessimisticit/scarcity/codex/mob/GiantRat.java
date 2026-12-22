package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.Attributes;
import com.pessimisticit.scarcity.world.model.BloodColor;
import com.pessimisticit.scarcity.world.model.Body;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.mob.Species;
import java.util.Map;

/** The giant rat: a {@link Rodent} of the {@link Swarm}. */
public final class GiantRat extends Rodent implements Swarm {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "giant-rat";

    private static final Map<String, String> COLOURS = colours(
            "body", "#7a6a58",
            "accent", "#b89a8a",
            "detail", "#4a3c30",
            "outline", "#1a140e");

    /** For Jackson, and the blank {@link #defaults()} fills. */
    private GiantRat() {
        super(PROTOTYPE, "giant rat");
    }

    /** The prototype: every giant rat of the game is made from it. */
    public static Species defaults() {
        return skilled(made(new GiantRat(), new Profile(500.0, 1.2, 8.0, 0.1, 3.0,
                new Attributes(0.5, 0.8, 6.0, 1.0),
                FIGHTER, new Body(true), BloodColor.RED,
                naturalWeapon(0.6, DamageTypes.PIERCING, 0.08, 0.8))),
                Map.entry("unarmed", 1.0),
                Map.entry("dodging", 2.0));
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
