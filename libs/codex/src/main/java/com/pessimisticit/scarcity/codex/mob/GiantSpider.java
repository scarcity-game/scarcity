package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.Attributes;
import com.pessimisticit.scarcity.world.model.BloodColor;
import com.pessimisticit.scarcity.world.model.Body;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.mob.Species;
import java.util.Map;

/** The giant spider: an {@link Arachnid} of the {@link Swarm}. */
public final class GiantSpider extends Arachnid implements Swarm {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "giant-spider";

    private static final Map<String, String> COLOURS = colours(
            "body", "#4a3a4a",
            "accent", "#c84a6a",
            "detail", "#2a1f2e",
            "outline", "#100a12");

    /** For Jackson, and the blank {@link #defaults()} fills. */
    private GiantSpider() {
        super(PROTOTYPE, "giant spider");
    }

    /** The prototype: every giant spider of the game is made from it. */
    public static Species defaults() {
        return skilled(made(new GiantSpider(), new Profile(20_000.0, 1.4, 10.0, 0.35, 13.0,
                new Attributes(4.0, 3.0, 8.0, 2.0),
                FIGHTER, new Body(false), BloodColor.GREEN,
                naturalWeapon(2.8, DamageTypes.PIERCING, 0.3, 1.0)),
                new Protection(1.5, 1.0, 0.8)),
                Map.entry("unarmed", 4.0),
                Map.entry("dodging", 3.0));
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
