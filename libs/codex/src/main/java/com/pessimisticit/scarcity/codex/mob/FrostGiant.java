package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.Attributes;
import com.pessimisticit.scarcity.world.model.BloodColor;
import com.pessimisticit.scarcity.world.model.Body;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.mob.Species;
import java.util.Map;

/** The frost giant: a {@link Giant} of the {@link Giantkin}. */
public final class FrostGiant extends Giant implements Giantkin {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "frost-giant";

    private static final Map<String, String> COLOURS = colours(
            "body", "#a8c0d8",
            "accent", "#f0f8ff",
            "detail", "#6a8298",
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
    protected Map<String, String> colours() {
        return COLOURS;
    }
}
