package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.Attributes;
import com.pessimisticit.scarcity.world.model.BloodColor;
import com.pessimisticit.scarcity.world.model.Body;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.mob.Species;
import java.util.Map;

/** The greater demon: a {@link Demon} of the {@link Demonic}. */
public final class GreaterDemon extends Demon implements Demonic {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "greater-demon";

    private static final Map<String, String> COLOURS = colours(
            "body", "#4a1a2a",
            "accent", "#f05a3a",
            "detail", "#2e0e3a",
            "outline", "#0e0408");

    /** For Jackson, and the blank {@link #defaults()} fills. */
    private GreaterDemon() {
        super(PROTOTYPE, "greater demon");
    }

    /** The prototype: every greater demon of the game is made from it. */
    public static Species defaults() {
        return skilled(made(new GreaterDemon(), new Profile(300_000.0, 1.4, 14.0, 0.7, 48.0,
                new Attributes(12.5, 11.0, 9.0, 10.0),
                FIGHTER, new Body(true), BloodColor.BLACK,
                naturalWeapon(7.0, new DamageTypes(0.6, 0.2, 0.2), 0.5, 1.0)),
                new Protection(7.0, 7.0, 5.0)),
                Map.entry("unarmed", 10.0),
                Map.entry("swords", 10.0),
                Map.entry("dodging", 5.0));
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
