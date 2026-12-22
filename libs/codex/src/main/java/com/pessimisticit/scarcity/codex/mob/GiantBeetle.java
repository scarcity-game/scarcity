package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.Attributes;
import com.pessimisticit.scarcity.world.model.BloodColor;
import com.pessimisticit.scarcity.world.model.Body;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.mob.Species;
import java.util.Map;

/** The giant beetle: an {@link Beetle} of the {@link Swarm}. */
public final class GiantBeetle extends Beetle implements Swarm {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "giant-beetle";

    private static final Map<String, String> COLOURS = colours(
            "body", "#3a5a4a",
            "accent", "#7ac0a0",
            "detail", "#25382e",
            "outline", "#0a120e");

    /** For Jackson, and the blank {@link #defaults()} fills. */
    private GiantBeetle() {
        super(PROTOTYPE, "giant beetle");
    }

    /** The prototype: every giant beetle of the game is made from it. */
    public static Species defaults() {
        return skilled(made(new GiantBeetle(), new Profile(6_000.0, 0.7, 8.0, 0.25, 12.0,
                new Attributes(3.0, 3.5, 3.0, 1.0),
                FIGHTER, new Body(false), BloodColor.YELLOW,
                naturalWeapon(2.2, new DamageTypes(0.6, 0.1, 0.3), 0.2, 1.2)),
                new Protection(4.0, 3.0, 2.5)),
                Map.entry("unarmed", 2.0),
                Map.entry("dodging", 1.0));
    }

    @Override
    protected String intelligence() {
        return GRAZER;
    }

    @Override
    protected Map<String, String> colours() {
        return COLOURS;
    }
}
