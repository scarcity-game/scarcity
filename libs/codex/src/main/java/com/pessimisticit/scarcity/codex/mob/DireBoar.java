package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.Attributes;
import com.pessimisticit.scarcity.world.model.BloodColor;
import com.pessimisticit.scarcity.world.model.Body;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.mob.Species;
import java.util.Map;

/** The dire boar: an {@link Ungulate} of the {@link Beast}. */
public final class DireBoar extends Ungulate implements Beast {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "dire-boar";

    private static final Map<String, String> COLOURS = colours(
            "body", "#5a3a2a",
            "accent", "#d8c8a8",
            "detail", "#3a2418",
            "outline", "#120a06");

    /** For Jackson, and the blank {@link #defaults()} fills. */
    private DireBoar() {
        super(PROTOTYPE, "dire boar");
    }

    /** The prototype: every dire boar of the game is made from it. */
    public static Species defaults() {
        return skilled(made(new DireBoar(), new Profile(200_000.0, 1.5, 8.0, 0.45, 18.0,
                new Attributes(5.0, 7.0, 4.0, 1.0),
                FIGHTER, new Body(true), BloodColor.RED,
                naturalWeapon(3.8, new DamageTypes(0.3, 0.7, 0.0), 0.35, 1.1)),
                new Protection(4.0, 3.0, 3.0)),
                Map.entry("unarmed", 5.0),
                Map.entry("dodging", 1.0));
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
