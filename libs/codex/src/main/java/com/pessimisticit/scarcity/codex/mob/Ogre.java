package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.Attributes;
import com.pessimisticit.scarcity.world.model.BloodColor;
import com.pessimisticit.scarcity.world.model.Body;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.mob.Species;
import java.util.Map;

/** The ogre: a {@link Giant} of the {@link Giantkin}. */
public final class Ogre extends Giant implements Giantkin {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "ogre";

    private static final Map<String, String> COLOURS = colours(
            "body", "#8a7a4a",
            "accent", "#d8c07a",
            "detail", "#6a5a38",
            "outline", "#1c180c");

    /** For Jackson, and the blank {@link #defaults()} fills. */
    private Ogre() {
        super(PROTOTYPE, "ogre");
    }

    /** The prototype: every ogre of the game is made from it. */
    public static Species defaults() {
        return skilled(made(new Ogre(), new Profile(250_000.0, 0.8, 10.0, 0.55, 22.0,
                new Attributes(5.0, 6.5, 3.0, 1.0),
                FIGHTER, new Body(true), BloodColor.RED,
                naturalWeapon(3.6, DamageTypes.BLUDGEONING, 0.6, 1.4)),
                new Protection(2.5, 2.0, 2.0)),
                Map.entry("unarmed", 5.0),
                Map.entry("clubs", 5.0),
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
