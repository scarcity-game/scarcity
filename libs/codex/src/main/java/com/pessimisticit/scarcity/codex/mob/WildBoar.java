package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.Attributes;
import com.pessimisticit.scarcity.world.model.BloodColor;
import com.pessimisticit.scarcity.world.model.Body;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.mob.Species;
import java.util.Map;

/** The wild boar: a {@link Ungulate} of the {@link Beast}. */
public final class WildBoar extends Ungulate implements Beast {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "wild-boar";

    private static final Map<String, String> COLOURS = colours(
            "body", "#7a5a4a",
            "accent", "#e0d6ba",
            "detail", "#3a281c",
            "outline", "#1a120b");

    /** For Jackson, and the blank {@link #defaults()} fills. */
    private WildBoar() {
        super(PROTOTYPE, "wild boar");
    }

    /** The prototype: every wild boar of the game is made from it. */
    public static Species defaults() {
        return skilled(made(new WildBoar(), new Profile(90_000.0, 1.4, 8.0, 0.4, 10.0,
                new Attributes(2.2, 4.0, 4.0, 1.0),
                FIGHTER, new Body(true), BloodColor.RED,
                naturalWeapon(2.4, new DamageTypes(0.3, 0.7, 0.0), 0.3, 1.0)),
                new Protection(2.0, 1.5, 1.5)),
                Map.entry("unarmed", 3.0),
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
