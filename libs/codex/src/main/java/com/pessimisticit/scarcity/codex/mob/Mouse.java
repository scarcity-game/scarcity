package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.Attributes;
import com.pessimisticit.scarcity.world.model.BloodColor;
import com.pessimisticit.scarcity.world.model.Body;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.mob.Species;
import java.util.List;
import java.util.Map;

/** The mouse: a {@link Rodent} of the {@link Vermin}. */
public final class Mouse extends Rodent implements Vermin {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "mouse";

    private static final Map<String, String> COLOURS = colours(
            "body", "#9a8c7c",
            "accent", "#d9a3a0",
            "detail", "#cbbfae",
            "outline", "#2a221b");

    /** For Jackson, and the blank {@link #defaults()} fills. */
    private Mouse() {
        super(PROTOTYPE, "mouse");
    }

    /** The prototype: every mouse of the game is made from it. */
    public static Species defaults() {
        return skilled(made(new Mouse(), new Profile(20.0, 0.5, 10.0, 0.04, 3.0,
                new Attributes(1.0, 0.5, 4.0, 1.0),
                List.of("step", "wait"), new Body(true), BloodColor.RED,
                naturalWeapon(0.45, DamageTypes.PIERCING, 0.05, 0.9))),
                Map.entry("dodging", 2.0));
    }

    @Override
    protected String intelligence() {
        return MICROBE;
    }

    @Override
    protected Map<String, String> colours() {
        return COLOURS;
    }
}
