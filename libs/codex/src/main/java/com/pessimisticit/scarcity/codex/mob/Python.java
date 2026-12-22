package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.Attributes;
import com.pessimisticit.scarcity.world.model.BloodColor;
import com.pessimisticit.scarcity.world.model.Body;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.mob.Species;
import java.util.Map;

/** The python: a {@link Serpent} of the {@link Reptile}. */
public final class Python extends Serpent implements Reptile {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "python";

    private static final Map<String, String> COLOURS = colours(
            "body", "#8a7a3a",
            "accent", "#d8c870",
            "detail", "#5a4e24",
            "outline", "#1a160a");

    /** For Jackson, and the blank {@link #defaults()} fills. */
    private Python() {
        super(PROTOTYPE, "python");
    }

    /** The prototype: every python of the game is made from it. */
    public static Species defaults() {
        return skilled(made(new Python(), new Profile(60_000.0, 0.9, 8.0, 0.3, 17.0,
                new Attributes(5.0, 5.0, 4.0, 1.0),
                FIGHTER, new Body(true), BloodColor.RED,
                naturalWeapon(3.0, DamageTypes.BLUDGEONING, 0.3, 1.4)),
                new Protection(2.0, 1.0, 1.5)),
                Map.entry("unarmed", 4.0),
                Map.entry("dodging", 1.0));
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
