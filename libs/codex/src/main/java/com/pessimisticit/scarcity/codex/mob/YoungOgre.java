package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.Attributes;
import com.pessimisticit.scarcity.world.model.BloodColor;
import com.pessimisticit.scarcity.world.model.Body;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.mob.Species;
import java.util.Map;

/** The young ogre: a {@link Giant} of the {@link Giantkin}. */
public final class YoungOgre extends Giant implements Giantkin {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "young-ogre";

    private static final Map<String, String> COLOURS = colours(
            "body", "#8a8a5a",
            "accent", "#c8b27a",
            "detail", "#a08a64",
            "outline", "#1b1a10");

    /** For Jackson, and the blank {@link #defaults()} fills. */
    private YoungOgre() {
        super(PROTOTYPE, "young ogre");
    }

    /** The prototype: every young ogre of the game is made from it. */
    public static Species defaults() {
        return skilled(made(new YoungOgre(), new Profile(150_000.0, 0.7, 10.0, 0.45, 10.0,
                new Attributes(2.5, 5.0, 3.0, 1.0),
                FIGHTER, new Body(true), BloodColor.RED,
                naturalWeapon(2.8, DamageTypes.BLUDGEONING, 0.6, 1.4)),
                new Protection(2.0, 1.5, 1.5)),
                Map.entry("unarmed", 4.0),
                Map.entry("clubs", 2.0));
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
