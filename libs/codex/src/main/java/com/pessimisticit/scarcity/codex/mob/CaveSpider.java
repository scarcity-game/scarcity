package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.Attributes;
import com.pessimisticit.scarcity.world.model.BloodColor;
import com.pessimisticit.scarcity.world.model.Body;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.mob.Species;
import java.util.Map;

/** The cave spider: a {@link Arachnid} of the {@link Swarm}. */
public final class CaveSpider extends Arachnid implements Swarm {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "cave-spider";

    private static final Map<String, String> COLOURS = colours(
            "body", "#5a4a3c",
            "accent", "#b8452e",
            "detail", "#3a2e24",
            "outline", "#15100b");

    /** For Jackson, and the blank {@link #defaults()} fills. */
    private CaveSpider() {
        super(PROTOTYPE, "cave spider");
    }

    /** The prototype: every cave spider of the game is made from it. */
    public static Species defaults() {
        return skilled(made(new CaveSpider(), new Profile(3_000.0, 1.3, 8.0, 0.2, 4.0,
                new Attributes(1.5, 1.8, 9.0, 1.0),
                FIGHTER, new Body(false), BloodColor.YELLOW,
                naturalWeapon(1.3, DamageTypes.PIERCING, 0.2, 1.0)),
                new Protection(1.0, 0.6, 0.4)),
                Map.entry("unarmed", 2.0),
                Map.entry("dodging", 2.0));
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
