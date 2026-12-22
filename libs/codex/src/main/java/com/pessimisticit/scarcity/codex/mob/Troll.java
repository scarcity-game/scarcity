package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.Attributes;
import com.pessimisticit.scarcity.world.model.BloodColor;
import com.pessimisticit.scarcity.world.model.Body;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.mob.Species;
import java.util.Map;

/** The troll: a {@link Giant} of the {@link Giantkin}. */
public final class Troll extends Giant implements Giantkin {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "troll";

    private static final Map<String, String> COLOURS = colours(
            "body", "#5a7a5a",
            "accent", "#c8d8a0",
            "detail", "#3a5a3e",
            "outline", "#0e1a10");

    /** For Jackson, and the blank {@link #defaults()} fills. */
    private Troll() {
        super(PROTOTYPE, "troll");
    }

    /** The prototype: every troll of the game is made from it. */
    public static Species defaults() {
        return skilled(made(new Troll(), new Profile(350_000.0, 1.0, 12.0, 0.5, 36.0,
                new Attributes(8.0, 9.0, 5.0, 2.0),
                FIGHTER, new Body(true), BloodColor.GREEN,
                naturalWeapon(5.0, new DamageTypes(0.6, 0.1, 0.3), 0.5, 1.1)),
                new Protection(3.5, 3.0, 3.0)),
                Map.entry("unarmed", 8.0),
                Map.entry("clubs", 4.0),
                Map.entry("dodging", 2.0));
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
