package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.Attributes;
import com.pessimisticit.scarcity.world.model.BloodColor;
import com.pessimisticit.scarcity.world.model.Body;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.mob.Species;
import java.util.Map;

/** The wild bull: an {@link Ungulate} of the {@link Beast}. */
public final class WildBull extends Ungulate implements Beast {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "wild-bull";

    private static final Map<String, String> COLOURS = colours(
            "body", "#3a2a22",
            "accent", "#e8d8c0",
            "detail", "#241812",
            "outline", "#0c0806");

    /** For Jackson, and the blank {@link #defaults()} fills. */
    private WildBull() {
        super(PROTOTYPE, "wild bull");
    }

    /** The prototype: every wild bull of the game is made from it. */
    public static Species defaults() {
        return skilled(made(new WildBull(), new Profile(450_000.0, 1.4, 8.0, 0.55, 22.0,
                new Attributes(6.0, 8.0, 4.0, 1.0),
                FIGHTER, new Body(true), BloodColor.RED,
                naturalWeapon(4.0, new DamageTypes(0.0, 0.5, 0.5), 0.4, 1.2)),
                new Protection(3.0, 2.5, 3.5)),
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
