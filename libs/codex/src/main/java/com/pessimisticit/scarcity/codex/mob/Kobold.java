package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.Attributes;
import com.pessimisticit.scarcity.world.model.BloodColor;
import com.pessimisticit.scarcity.world.model.Body;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.mob.Species;
import java.util.Map;

/** The kobold: a {@link Smallfolk} of the {@link Goblinkin}. */
public final class Kobold extends Smallfolk implements Goblinkin {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "kobold";

    private static final Map<String, String> COLOURS = colours(
            "body", "#a0603a",
            "accent", "#d8c060",
            "detail", "#7a8a50",
            "outline", "#1e1410");

    /** For Jackson, and the blank {@link #defaults()} fills. */
    private Kobold() {
        super(PROTOTYPE, "kobold");
    }

    /** The prototype: every kobold of the game is made from it. */
    public static Species defaults() {
        return skilled(made(new Kobold(), new Profile(25_000.0, 0.8, 10.0, 0.2, 5.0,
                new Attributes(1.2, 1.6, 5.0, 2.0),
                FIGHTER, new Body(true), BloodColor.RED,
                naturalWeapon(1.2, DamageTypes.BLUDGEONING, 0.25, 1.0)),
                new Protection(1.0, 0.7, 0.5)),
                Map.entry("unarmed", 2.0),
                Map.entry("daggers", 1.0),
                Map.entry("dodging", 1.0));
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
