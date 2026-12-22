package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.Attributes;
import com.pessimisticit.scarcity.world.model.BloodColor;
import com.pessimisticit.scarcity.world.model.Body;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.mob.Species;
import java.util.Map;

/** The giant scorpion: an {@link Arachnid} of the {@link Swarm}. */
public final class GiantScorpion extends Arachnid implements Swarm {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "giant-scorpion";

    private static final Map<String, String> COLOURS = colours(
            "body", "#a88a4a",
            "accent", "#e8c860",
            "detail", "#6a5430",
            "outline", "#1c1608");

    /** For Jackson, and the blank {@link #defaults()} fills. */
    private GiantScorpion() {
        super(PROTOTYPE, "giant scorpion");
    }

    /** The prototype: every giant scorpion of the game is made from it. */
    public static Species defaults() {
        return skilled(made(new GiantScorpion(), new Profile(30_000.0, 1.0, 8.0, 0.4, 18.0,
                new Attributes(5.5, 4.0, 5.0, 1.0),
                FIGHTER, new Body(false), BloodColor.YELLOW,
                naturalWeapon(3.4, new DamageTypes(0.3, 0.7, 0.0), 0.4, 1.1)),
                new Protection(5.0, 4.0, 2.5)),
                Map.entry("unarmed", 4.0),
                Map.entry("dodging", 1.0));
    }

    @Override
    protected String intelligence() {
        return PREDATOR;
    }

    @Override
    protected Map<String, String> colours() {
        return COLOURS;
    }
}
