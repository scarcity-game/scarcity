package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.Attributes;
import com.pessimisticit.scarcity.world.model.BloodColor;
import com.pessimisticit.scarcity.world.model.Body;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.mob.Species;
import java.util.Map;

/** The panther: a {@link Feline} of the {@link Beast}. */
public final class Panther extends Feline implements Beast {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "panther";

    private static final Map<String, String> COLOURS = colours(
            "body", "#3a3a4a",
            "accent", "#8a9ac8",
            "detail", "#22222c",
            "outline", "#08080c");

    /** For Jackson, and the blank {@link #defaults()} fills. */
    private Panther() {
        super(PROTOTYPE, "panther");
    }

    /** The prototype: every panther of the game is made from it. */
    public static Species defaults() {
        return skilled(made(new Panther(), new Profile(60_000.0, 2.2, 12.0, 0.3, 18.0,
                new Attributes(5.5, 4.5, 10.0, 2.0),
                FIGHTER, new Body(true), BloodColor.RED,
                naturalWeapon(3.4, new DamageTypes(0.7, 0.3, 0.0), 0.3, 0.8)),
                new Protection(1.0, 0.7, 0.7)),
                Map.entry("unarmed", 5.0),
                Map.entry("dodging", 6.0));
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
