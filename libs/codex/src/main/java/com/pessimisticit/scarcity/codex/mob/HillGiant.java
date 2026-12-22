package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.Attributes;
import com.pessimisticit.scarcity.world.model.BloodColor;
import com.pessimisticit.scarcity.world.model.Body;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.mob.Species;
import java.util.Map;

/** The hill giant: a {@link Titan} of the {@link Giantkin}. */
public final class HillGiant extends Titan implements Giantkin {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "hill-giant";

    private static final Map<String, String> COLOURS = colours(
            "skin", "#c0946a",
            "hair", "#6a4528",
            "eyes", "#2a1c10",
            "primary", "#6a5a3c",
            "secondary", "#8a7a52",
            "limbs", "#5a4a32",
            "outline", "#201a0e");

    /** For Jackson, and the blank {@link #defaults()} fills. */
    private HillGiant() {
        super(PROTOTYPE, "hill giant");
    }

    /** The prototype: every hill giant of the game is made from it. */
    public static Species defaults() {
        return skilled(made(new HillGiant(), new Profile(450_000.0, 0.9, 14.0, 0.85, 44.0,
                new Attributes(11.0, 12.0, 4.0, 2.0),
                FIGHTER, new Body(true), BloodColor.RED,
                naturalWeapon(5.8, DamageTypes.BLUDGEONING, 0.7, 1.5)),
                new Protection(3.0, 2.5, 3.0)),
                Map.entry("unarmed", 8.0),
                Map.entry("clubs", 9.0),
                Map.entry("hammers", 5.0),
                Map.entry("armour", 3.0),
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
