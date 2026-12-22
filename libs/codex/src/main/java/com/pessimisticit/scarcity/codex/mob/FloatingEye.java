package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.Attributes;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.mob.Species;
import java.util.Map;

/** The floating eye: a {@link Eye} of the {@link Aberration}. */
public final class FloatingEye extends Eye implements Aberration {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "floating-eye";

    private static final Map<String, String> COLOURS = colours(
            "body", "#d6c8b4",
            "accent", "#4f8ac0",
            "detail", "#9a4a40",
            "outline", "#1d1612");

    /** For Jackson, and the blank {@link #defaults()} fills. */
    private FloatingEye() {
        super(PROTOTYPE, "floating eye");
    }

    /** The prototype: every floating eye of the game is made from it. */
    public static Species defaults() {
        return skilled(made(new FloatingEye(), new Profile(3_000.0, 0.3, 12.0, 0.2, 5.0,
                new Attributes(1.5, 0.5, 2.0, 2.0),
                FIGHTER, null, null,
                naturalWeapon(0.4, DamageTypes.BLUDGEONING, 0.2, 1.2))),
                Map.entry("unarmed", 1.0));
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
