package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.Attributes;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.mob.Species;
import java.util.Map;

/** The green slime: a {@link Ooze} of the {@link Aberration}. */
public final class GreenSlime extends Ooze implements Aberration {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "green-slime";

    private static final Map<String, String> COLOURS = colours(
            "body", "#5d9a4a",
            "accent", "#d9e6a0",
            "detail", "#3a5a2e",
            "outline", "#121c0e");

    /** For Jackson, and the blank {@link #defaults()} fills. */
    private GreenSlime() {
        super(PROTOTYPE, "green slime");
    }

    /** The prototype: every green slime of the game is made from it. */
    public static Species defaults() {
        return skilled(made(new GreenSlime(), new Profile(20_000.0, 0.4, 6.0, 0.3, 7.0,
                new Attributes(1.5, 2.0, 1.0, 1.0),
                FIGHTER, null, null,
                naturalWeapon(1.5, DamageTypes.BLUDGEONING, 0.3, 1.2)),
                new Protection(1.0, 1.0, 0.0)),
                Map.entry("unarmed", 1.0));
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
