package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.Attributes;
import com.pessimisticit.scarcity.world.model.BloodColor;
import com.pessimisticit.scarcity.world.model.Body;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.mob.Species;
import java.util.Map;

/** The wild dog: a {@link Canine} of the {@link Beast}. */
public final class WildDog extends Canine implements Beast {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "wild-dog";

    private static final Map<String, String> COLOURS = colours(
            "body", "#a07846",
            "accent", "#e8d9a8",
            "detail", "#6e4f2e",
            "outline", "#2a1c10");

    /** For Jackson, and the blank {@link #defaults()} fills. */
    private WildDog() {
        super(PROTOTYPE, "wild dog");
    }

    /** The prototype: every wild dog of the game is made from it. */
    public static Species defaults() {
        return skilled(made(new WildDog(), new Profile(18_000.0, 1.6, 10.0, 0.22, 6.0,
                new Attributes(1.8, 3.0, 8.0, 1.0),
                FIGHTER, new Body(true), BloodColor.RED,
                naturalWeapon(2.0, DamageTypes.PIERCING, 0.25, 0.9)),
                new Protection(0.5, 0.3, 0.3)),
                Map.entry("unarmed", 3.0),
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
