package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.Attributes;
import com.pessimisticit.scarcity.world.model.BloodColor;
import com.pessimisticit.scarcity.world.model.Body;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.mob.Species;
import java.util.Map;

/** The lesser demon: a {@link Demon} of the {@link Demonic}. */
public final class LesserDemon extends Demon implements Demonic {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "lesser-demon";

    private static final Map<String, String> COLOURS = colours(
            "body", "#8a2a3a",
            "accent", "#f09a38",
            "detail", "#5a1a4a",
            "outline", "#1c060a");

    /** For Jackson, and the blank {@link #defaults()} fills. */
    private LesserDemon() {
        super(PROTOTYPE, "lesser demon");
    }

    /** The prototype: every lesser demon of the game is made from it. */
    public static Species defaults() {
        return skilled(made(new LesserDemon(), new Profile(120_000.0, 1.3, 12.0, 0.35, 26.0,
                new Attributes(7.0, 6.5, 7.0, 6.0),
                FIGHTER, new Body(true), BloodColor.BLACK,
                naturalWeapon(4.2, DamageTypes.SLASHING, 0.4, 1.0)),
                new Protection(3.0, 3.0, 3.0)),
                Map.entry("unarmed", 7.0),
                Map.entry("flails", 4.0),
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
