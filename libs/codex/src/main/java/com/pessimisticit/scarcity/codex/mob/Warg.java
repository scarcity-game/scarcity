package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.Attributes;
import com.pessimisticit.scarcity.world.model.BloodColor;
import com.pessimisticit.scarcity.world.model.Body;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.mob.Species;
import java.util.Map;

/** The warg: a {@link Canine} of the {@link Goblinkin}. */
public final class Warg extends Canine implements Goblinkin {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "warg";

    private static final Map<String, String> COLOURS = colours(
            "body", "#6a4a3a",
            "accent", "#c89a5a",
            "detail", "#3e2a20",
            "outline", "#140c08");

    /** For Jackson, and the blank {@link #defaults()} fills. */
    private Warg() {
        super(PROTOTYPE, "warg");
    }

    /** The prototype: every warg of the game is made from it. */
    public static Species defaults() {
        return skilled(made(new Warg(), new Profile(60_000.0, 2.0, 12.0, 0.35, 15.0,
                new Attributes(4.5, 4.0, 7.0, 3.0),
                FIGHTER, new Body(true), BloodColor.RED,
                naturalWeapon(3.0, new DamageTypes(0.1, 0.9, 0.0), 0.3, 0.9)),
                new Protection(1.2, 0.8, 0.8)),
                Map.entry("unarmed", 4.0),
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
