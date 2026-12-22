package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.Attributes;
import com.pessimisticit.scarcity.world.model.BloodColor;
import com.pessimisticit.scarcity.world.model.Body;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.mob.Species;
import java.util.Map;

/** The orc: a {@link Humanoid} of the {@link Goblinkin}. */
public final class Orc extends Humanoid implements Goblinkin {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "orc";

    private static final Map<String, String> COLOURS = colours(
            "skin", "#5a6a4a",
            "hair", "#14140e",
            "eyes", "#d84a3a",
            "primary", "#5a4a3a",
            "secondary", "#6a2a22",
            "limbs", "#3e3428",
            "outline", "#14100a");

    /** For Jackson, and the blank {@link #defaults()} fills. */
    private Orc() {
        super(PROTOTYPE, "orc");
    }

    /** The prototype: every orc of the game is made from it. */
    public static Species defaults() {
        return skilled(made(new Orc(), new Profile(85_000.0, 0.85, 10.0, 0.3, 14.0,
                new Attributes(4.0, 4.0, 4.0, 2.0),
                FIGHTER, new Body(true), BloodColor.RED,
                naturalWeapon(2.2, DamageTypes.BLUDGEONING, 0.25, 1.0)),
                new Protection(0.5, 0.3, 0.5)),
                Map.entry("unarmed", 3.0),
                Map.entry("axes", 3.0),
                Map.entry("clubs", 2.0),
                Map.entry("shields", 2.0),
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
