package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.Attributes;
import com.pessimisticit.scarcity.world.model.BloodColor;
import com.pessimisticit.scarcity.world.model.Body;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.mob.Species;
import java.util.Map;

/** The fire ant: an {@link Ant} of the {@link Swarm}. */
public final class FireAnt extends Ant implements Swarm {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "fire-ant";

    private static final Map<String, String> COLOURS = colours(
            "body", "#b8402a",
            "accent", "#e87a3a",
            "detail", "#6a2418",
            "outline", "#1c0a06");

    /** For Jackson, and the blank {@link #defaults()} fills. */
    private FireAnt() {
        super(PROTOTYPE, "fire ant");
    }

    /** The prototype: every fire ant of the game is made from it. */
    public static Species defaults() {
        return skilled(made(new FireAnt(), new Profile(80.0, 1.4, 8.0, 0.06, 2.0,
                new Attributes(0.8, 0.6, 7.0, 1.0),
                FIGHTER, new Body(false), BloodColor.YELLOW,
                naturalWeapon(0.7, new DamageTypes(0.2, 0.8, 0.0), 0.08, 0.7)),
                new Protection(0.6, 0.4, 0.2)),
                Map.entry("unarmed", 1.5),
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
