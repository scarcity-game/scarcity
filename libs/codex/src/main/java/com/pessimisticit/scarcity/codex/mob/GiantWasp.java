package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.Attributes;
import com.pessimisticit.scarcity.world.model.BloodColor;
import com.pessimisticit.scarcity.world.model.Body;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.mob.Species;
import java.util.Map;

/** The giant wasp: a {@link Insect} of the {@link Swarm}. */
public final class GiantWasp extends Insect implements Swarm {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "giant-wasp";

    private static final Map<String, String> COLOURS = colours(
            "body", "#c9a02a",
            "accent", "#2a2016",
            "detail", "#e6e0c8",
            "outline", "#1d1810");

    /** For Jackson, and the blank {@link #defaults()} fills. */
    private GiantWasp() {
        super(PROTOTYPE, "giant wasp");
    }

    /** The prototype: every giant wasp of the game is made from it. */
    public static Species defaults() {
        return skilled(made(new GiantWasp(), new Profile(150.0, 2.0, 8.0, 0.08, 2.0,
                new Attributes(1.2, 1.0, 10.0, 1.0),
                FIGHTER, new Body(false), BloodColor.YELLOW,
                naturalWeapon(0.8, DamageTypes.PIERCING, 0.12, 0.7)),
                new Protection(0.8, 0.5, 0.3)),
                Map.entry("unarmed", 2.0),
                Map.entry("dodging", 4.0));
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
