package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.Attributes;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.mob.Species;
import java.util.Map;

/** The black pudding: an {@link Ooze} of the {@link Aberration}. */
public final class BlackPudding extends Ooze implements Aberration {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "black-pudding";

    private static final Map<String, String> COLOURS = colours(
            "body", "#3a3a42",
            "accent", "#8a8aa0",
            "detail", "#22222a",
            "outline", "#08080c");

    /** For Jackson, and the blank {@link #defaults()} fills. */
    private BlackPudding() {
        super(PROTOTYPE, "black pudding");
    }

    /** The prototype: every black pudding of the game is made from it. */
    public static Species defaults() {
        return skilled(made(new BlackPudding(), new Profile(300_000.0, 0.4, 6.0, 0.6, 42.0,
                new Attributes(10.5, 9.0, 1.0, 1.0),
                FIGHTER, null, null,
                naturalWeapon(5.5, DamageTypes.BLUDGEONING, 0.45, 1.2)),
                new Protection(8.0, 9.0, 2.0)),
                Map.entry("unarmed", 6.0));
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
