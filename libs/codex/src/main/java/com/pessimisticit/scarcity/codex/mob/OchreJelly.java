package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.Attributes;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.mob.Species;
import java.util.Map;

/** The ochre jelly: an {@link Ooze} of the {@link Aberration}. */
public final class OchreJelly extends Ooze implements Aberration {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "ochre-jelly";

    private static final Map<String, String> COLOURS = colours(
            "body", "#c89a3a",
            "accent", "#f0d880",
            "detail", "#7a5a1e",
            "outline", "#201606");

    /** For Jackson, and the blank {@link #defaults()} fills. */
    private OchreJelly() {
        super(PROTOTYPE, "ochre jelly");
    }

    /** The prototype: every ochre jelly of the game is made from it. */
    public static Species defaults() {
        return skilled(made(new OchreJelly(), new Profile(120_000.0, 0.4, 6.0, 0.5, 28.0,
                new Attributes(7.0, 7.0, 1.0, 1.0),
                FIGHTER, null, null,
                naturalWeapon(4.2, DamageTypes.BLUDGEONING, 0.35, 1.2)),
                new Protection(5.0, 6.0, 1.0)),
                Map.entry("unarmed", 4.0));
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
