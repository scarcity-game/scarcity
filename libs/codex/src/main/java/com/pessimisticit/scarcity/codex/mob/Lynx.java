package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.Attributes;
import com.pessimisticit.scarcity.world.model.BloodColor;
import com.pessimisticit.scarcity.world.model.Body;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.mob.Species;
import java.util.Map;

/** The lynx: a {@link Feline} of the {@link Beast}. */
public final class Lynx extends Feline implements Beast {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "lynx";

    private static final Map<String, String> COLOURS = colours(
            "body", "#a89a7a",
            "accent", "#e8e0c8",
            "detail", "#645a44",
            "outline", "#1a160e");

    /** For Jackson, and the blank {@link #defaults()} fills. */
    private Lynx() {
        super(PROTOTYPE, "lynx");
    }

    /** The prototype: every lynx of the game is made from it. */
    public static Species defaults() {
        return skilled(made(new Lynx(), new Profile(18_000.0, 2.0, 12.0, 0.25, 9.0,
                new Attributes(3.0, 2.8, 9.0, 2.0),
                FIGHTER, new Body(true), BloodColor.RED,
                naturalWeapon(2.4, new DamageTypes(0.7, 0.3, 0.0), 0.25, 0.8)),
                new Protection(0.6, 0.4, 0.4)),
                Map.entry("unarmed", 4.0),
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
