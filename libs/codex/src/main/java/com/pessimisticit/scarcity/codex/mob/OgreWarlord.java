package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.Attributes;
import com.pessimisticit.scarcity.world.model.BloodColor;
import com.pessimisticit.scarcity.world.model.Body;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.mob.Species;
import java.util.Map;

/** The ogre warlord: a {@link Giant} of the {@link Giantkin}. */
public final class OgreWarlord extends Giant implements Giantkin {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "ogre-warlord";

    private static final Map<String, String> COLOURS = colours(
            "body", "#7a6a3a",
            "accent", "#d84a3a",
            "detail", "#584a2a",
            "outline", "#1a140a");

    /** For Jackson, and the blank {@link #defaults()} fills. */
    private OgreWarlord() {
        super(PROTOTYPE, "ogre warlord");
    }

    /** The prototype: every ogre warlord of the game is made from it. */
    public static Species defaults() {
        return skilled(made(new OgreWarlord(), new Profile(300_000.0, 0.85, 12.0, 0.65, 34.0,
                new Attributes(8.5, 9.0, 4.0, 2.0),
                FIGHTER, new Body(true), BloodColor.RED,
                naturalWeapon(4.6, DamageTypes.BLUDGEONING, 0.6, 1.4)),
                new Protection(3.0, 2.5, 2.5)),
                Map.entry("unarmed", 6.0),
                Map.entry("hammers", 7.0),
                Map.entry("clubs", 6.0),
                Map.entry("armour", 2.0),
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
