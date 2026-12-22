package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.Attributes;
import com.pessimisticit.scarcity.world.model.BloodColor;
import com.pessimisticit.scarcity.world.model.Body;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.mob.Species;
import java.util.Map;

/** The giant centipede: an {@link Centipede} of the {@link Swarm}. */
public final class GiantCentipede extends Centipede implements Swarm {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "giant-centipede";

    private static final Map<String, String> COLOURS = colours(
            "body", "#8a4a2a",
            "accent", "#d8a030",
            "detail", "#5a3a22",
            "outline", "#1a0f08");

    /** For Jackson, and the blank {@link #defaults()} fills. */
    private GiantCentipede() {
        super(PROTOTYPE, "giant centipede");
    }

    /** The prototype: every giant centipede of the game is made from it. */
    public static Species defaults() {
        return skilled(made(new GiantCentipede(), new Profile(1_500.0, 1.5, 8.0, 0.15, 6.0,
                new Attributes(2.5, 1.6, 7.0, 1.0),
                FIGHTER, new Body(false), BloodColor.YELLOW,
                naturalWeapon(1.6, new DamageTypes(0.2, 0.8, 0.0), 0.15, 0.8)),
                new Protection(1.5, 1.0, 0.6)),
                Map.entry("unarmed", 2.5),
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
