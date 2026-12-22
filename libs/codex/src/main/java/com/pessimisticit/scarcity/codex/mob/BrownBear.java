package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.Attributes;
import com.pessimisticit.scarcity.world.model.BloodColor;
import com.pessimisticit.scarcity.world.model.Body;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.mob.Species;
import java.util.Map;

/** The brown bear: a {@link Bear} of the {@link Beast}. */
public final class BrownBear extends Bear implements Beast {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "brown-bear";

    private static final Map<String, String> COLOURS = colours(
            "body", "#6a4a2e",
            "accent", "#c8a070",
            "detail", "#3e2a18",
            "outline", "#140c06");

    /** For Jackson, and the blank {@link #defaults()} fills. */
    private BrownBear() {
        super(PROTOTYPE, "brown bear");
    }

    /** The prototype: every brown bear of the game is made from it. */
    public static Species defaults() {
        return skilled(made(new BrownBear(), new Profile(300_000.0, 1.5, 10.0, 0.5, 24.0,
                new Attributes(6.5, 8.0, 5.0, 2.0),
                FIGHTER, new Body(true), BloodColor.RED,
                naturalWeapon(4.2, new DamageTypes(0.8, 0.1, 0.1), 0.35, 1.1)),
                new Protection(3.0, 2.5, 2.5)),
                Map.entry("unarmed", 6.0),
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
