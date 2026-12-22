package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.Attributes;
import com.pessimisticit.scarcity.world.model.BloodColor;
import com.pessimisticit.scarcity.world.model.Body;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.mob.Species;
import java.util.Map;

/** The orc chieftain: a {@link Humanoid} of the {@link Goblinkin}. */
public final class OrcChieftain extends Humanoid implements Goblinkin {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "orc-chieftain";

    private static final Map<String, String> COLOURS = colours(
            "skin", "#3e4e34",
            "hair", "#0a0a08",
            "eyes", "#f0583a",
            "primary", "#2e2a26",
            "secondary", "#c8a030",
            "limbs", "#26221c",
            "outline", "#0c0a06");

    /** For Jackson, and the blank {@link #defaults()} fills. */
    private OrcChieftain() {
        super(PROTOTYPE, "orc chieftain");
    }

    /** The prototype: every orc chieftain of the game is made from it. */
    public static Species defaults() {
        return skilled(made(new OrcChieftain(), new Profile(110_000.0, 0.9, 12.0, 0.3, 28.0,
                new Attributes(8.0, 7.0, 6.0, 3.0),
                FIGHTER, new Body(true), BloodColor.RED,
                naturalWeapon(3.4, DamageTypes.BLUDGEONING, 0.3, 1.0)),
                new Protection(1.0, 0.7, 0.8)),
                Map.entry("unarmed", 5.0),
                Map.entry("axes", 8.0),
                Map.entry("swords", 6.0),
                Map.entry("shields", 5.0),
                Map.entry("armour", 4.0),
                Map.entry("dodging", 3.0));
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
