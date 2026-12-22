package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.Attributes;
import com.pessimisticit.scarcity.world.model.BloodColor;
import com.pessimisticit.scarcity.world.model.Body;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.mob.Species;
import java.util.Map;

/** The frost giant: a {@link Titan} of the {@link Giantkin}. */
public final class FrostGiant extends Titan implements Giantkin {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "frost-giant";

    private static final Map<String, String> COLOURS = colours(
            "skin", "#a8c4d8",
            "hair", "#e8eef2",
            "eyes", "#3a6a9a",
            "primary", "#4a5a70",
            "secondary", "#9ab0c4",
            "limbs", "#3e4a5e",
            "outline", "#141c24");

    /** For Jackson, and the blank {@link #defaults()} fills. */
    private FrostGiant() {
        super(PROTOTYPE, "frost giant");
    }

    /** The prototype: every frost giant of the game is made from it. */
    public static Species defaults() {
        return skilled(made(new FrostGiant(), new Profile(600_000.0, 0.95, 14.0, 1.0, 55.0,
                new Attributes(13.5, 14.0, 5.0, 4.0),
                FIGHTER, new Body(true), BloodColor.BLUE,
                naturalWeapon(6.5, DamageTypes.BLUDGEONING, 0.7, 1.5)),
                new Protection(4.0, 3.0, 5.0)),
                Map.entry("unarmed", 9.0),
                Map.entry("axes", 11.0),
                Map.entry("hammers", 6.0),
                Map.entry("armour", 6.0),
                Map.entry("dodging", 2.0));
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
