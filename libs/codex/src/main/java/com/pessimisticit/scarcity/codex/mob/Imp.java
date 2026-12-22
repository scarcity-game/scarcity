package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.Attributes;
import com.pessimisticit.scarcity.world.model.BloodColor;
import com.pessimisticit.scarcity.world.model.Body;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.mob.Species;
import java.util.Map;

/** The imp: a {@link Demon} of the {@link Demonic}. */
public final class Imp extends Demon implements Demonic {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "imp";

    private static final Map<String, String> COLOURS = colours(
            "body", "#b04a3a",
            "accent", "#f2b84a",
            "detail", "#7a3a5a",
            "outline", "#1d0a08");

    /** For Jackson, and the blank {@link #defaults()} fills. */
    private Imp() {
        super(PROTOTYPE, "imp");
    }

    /** The prototype: every imp of the game is made from it. */
    public static Species defaults() {
        return skilled(made(new Imp(), new Profile(12_000.0, 1.3, 10.0, 0.2, 6.0,
                new Attributes(2.0, 2.0, 8.0, 4.0),
                FIGHTER, new Body(true), BloodColor.BLACK,
                naturalWeapon(1.5, DamageTypes.SLASHING, 0.25, 0.9)),
                new Protection(0.5, 0.5, 0.5)),
                Map.entry("unarmed", 3.0),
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
