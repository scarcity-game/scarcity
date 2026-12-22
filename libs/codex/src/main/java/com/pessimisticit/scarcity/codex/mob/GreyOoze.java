package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.Attributes;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.mob.Species;
import java.util.Map;

/** The grey ooze: an {@link Ooze} of the {@link Aberration}. */
public final class GreyOoze extends Ooze implements Aberration {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "grey-ooze";

    private static final Map<String, String> COLOURS = colours(
            "body", "#8a8e92",
            "accent", "#d0d4d8",
            "detail", "#585c60",
            "outline", "#16181a");

    /** For Jackson, and the blank {@link #defaults()} fills. */
    private GreyOoze() {
        super(PROTOTYPE, "grey ooze");
    }

    /** The prototype: every grey ooze of the game is made from it. */
    public static Species defaults() {
        return skilled(made(new GreyOoze(), new Profile(40_000.0, 0.35, 6.0, 0.35, 15.0,
                new Attributes(3.5, 4.0, 1.0, 1.0),
                FIGHTER, null, null,
                naturalWeapon(2.5, DamageTypes.BLUDGEONING, 0.3, 1.3)),
                new Protection(3.0, 4.0, 0.5)),
                Map.entry("unarmed", 2.0));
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
