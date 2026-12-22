package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.Attributes;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.mob.Species;
import java.util.Map;

/** The ghost: a {@link Spectre} of the {@link Undead}. */
public final class Ghost extends Spectre implements Undead {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "ghost";

    private static final Map<String, String> COLOURS = colours(
            "body", "#9ca8b8",
            "accent", "#7ae0d0",
            "detail", "#2c323c",
            "outline", "#101216");

    /** For Jackson, and the blank {@link #defaults()} fills. */
    private Ghost() {
        super(PROTOTYPE, "ghost");
    }

    /** The prototype: every ghost of the game is made from it. */
    public static Species defaults() {
        return skilled(made(new Ghost(), new Profile(100.0, 0.9, 12.0, 0.25, 5.0,
                new Attributes(2.0, 1.5, 6.0, 3.0),
                FIGHTER, null, null,
                naturalWeapon(1.1, DamageTypes.SLASHING, 0.3, 1.0))),
                Map.entry("unarmed", 2.0),
                Map.entry("daggers", 1.0),
                Map.entry("dodging", 3.0));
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
