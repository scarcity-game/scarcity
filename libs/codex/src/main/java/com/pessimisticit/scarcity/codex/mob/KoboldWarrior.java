package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.Attributes;
import com.pessimisticit.scarcity.world.model.BloodColor;
import com.pessimisticit.scarcity.world.model.Body;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.mob.Species;
import java.util.Map;

/** The kobold warrior: a {@link Smallfolk} of the {@link Goblinkin}. */
public final class KoboldWarrior extends Smallfolk implements Goblinkin {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "kobold-warrior";

    private static final Map<String, String> COLOURS = colours(
            "body", "#8a4a2a",
            "accent", "#e8c840",
            "detail", "#5a7a40",
            "outline", "#1c1008");

    /** For Jackson, and the blank {@link #defaults()} fills. */
    private KoboldWarrior() {
        super(PROTOTYPE, "kobold warrior");
    }

    /** The prototype: every kobold warrior of the game is made from it. */
    public static Species defaults() {
        return skilled(made(new KoboldWarrior(), new Profile(28_000.0, 0.85, 10.0, 0.2, 9.0,
                new Attributes(2.2, 2.2, 5.0, 2.0),
                FIGHTER, new Body(true), BloodColor.RED,
                naturalWeapon(1.4, DamageTypes.BLUDGEONING, 0.25, 1.0)),
                new Protection(1.5, 1.0, 0.7)),
                Map.entry("unarmed", 2.0),
                Map.entry("spears", 2.0),
                Map.entry("daggers", 2.0),
                Map.entry("shields", 1.0),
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
