package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.Attributes;
import com.pessimisticit.scarcity.world.model.BloodColor;
import com.pessimisticit.scarcity.world.model.Body;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.mob.Species;
import java.util.Map;

/** The ancient dragon: a {@link Dragon} of the {@link Reptile}. */
public final class AncientDragon extends Dragon implements Reptile {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "ancient-dragon";

    private static final Map<String, String> COLOURS = colours(
            "body", "#6a2a8a",
            "accent", "#e8c050",
            "detail", "#3e1a54",
            "outline", "#12081a");

    /** For Jackson, and the blank {@link #defaults()} fills. */
    private AncientDragon() {
        super(PROTOTYPE, "ancient dragon");
    }

    /** The prototype: every ancient dragon of the game is made from it. */
    public static Species defaults() {
        return skilled(made(new AncientDragon(), new Profile(1_500_000.0, 1.4, 14.0, 1.2, 60.0,
                new Attributes(15.0, 13.0, 8.0, 10.0),
                FIGHTER, new Body(true), BloodColor.RED,
                naturalWeapon(10.0, new DamageTypes(0.5, 0.4, 0.1), 0.7, 1.4)),
                new Protection(12.0, 11.0, 9.0)),
                Map.entry("unarmed", 11.0),
                Map.entry("dodging", 5.0));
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
