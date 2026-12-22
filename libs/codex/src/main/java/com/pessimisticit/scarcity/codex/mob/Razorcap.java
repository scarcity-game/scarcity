package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.Attributes;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.mob.Species;
import java.util.Map;

/** The razorcap: a {@link Fungus} of the {@link Aberration}. */
public final class Razorcap extends Fungus implements Aberration {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "razorcap";

    private static final Map<String, String> COLOURS = colours(
            "body", "#9a4a5a",
            "accent", "#f0c0c8",
            "detail", "#5e2a36",
            "outline", "#1a0a0e");

    /** For Jackson, and the blank {@link #defaults()} fills. */
    private Razorcap() {
        super(PROTOTYPE, "razorcap");
    }

    /** The prototype: every razorcap of the game is made from it. */
    public static Species defaults() {
        return skilled(made(new Razorcap(), new Profile(8_000.0, 0.15, 6.0, 0.25, 9.0,
                new Attributes(2.5, 2.0, 1.0, 1.0),
                FIGHTER, null, null,
                naturalWeapon(2.2, DamageTypes.SLASHING, 0.25, 1.1)),
                new Protection(1.0, 1.0, 0.5)),
                Map.entry("unarmed", 2.0));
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
