package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.Attributes;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.mob.Species;
import java.util.Map;

/** The wraith: a {@link Spectre} of the {@link Undead}. */
public final class Wraith extends Spectre implements Undead {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "wraith";

    private static final Map<String, String> COLOURS = colours(
            "body", "#6a6a88",
            "accent", "#b86af0",
            "detail", "#34344a",
            "outline", "#0a0a14");

    /** For Jackson, and the blank {@link #defaults()} fills. */
    private Wraith() {
        super(PROTOTYPE, "wraith");
    }

    /** The prototype: every wraith of the game is made from it. */
    public static Species defaults() {
        return skilled(made(new Wraith(), new Profile(100.0, 1.1, 14.0, 0.27, 24.0,
                new Attributes(7.0, 3.0, 8.0, 8.0),
                FIGHTER, null, null,
                naturalWeapon(4.2, DamageTypes.SLASHING, 0.35, 1.0)),
                new Protection(5.0, 6.0, 4.0)),
                Map.entry("unarmed", 6.0),
                Map.entry("daggers", 3.0),
                Map.entry("dodging", 6.0));
    }

    @Override
    protected String intelligence() {
        return BRAWLER;
    }

    @Override
    protected Map<String, String> colours() {
        return COLOURS;
    }
}
