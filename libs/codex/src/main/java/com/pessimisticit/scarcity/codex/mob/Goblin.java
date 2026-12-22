package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.Attributes;
import com.pessimisticit.scarcity.world.model.BloodColor;
import com.pessimisticit.scarcity.world.model.Body;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.mob.Species;
import java.util.Map;

/** The goblin: a {@link Humanoid} of the {@link Goblinkin}. */
public final class Goblin extends Humanoid implements Goblinkin {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "goblin";

    private static final Map<String, String> COLOURS = colours(
            "skin", "#7f9a4a",
            "hair", "#2e2a1a",
            "eyes", "#d9b13a",
            "primary", "#5f4b32",
            "secondary", "#b0532e",
            "limbs", "#4c3c28",
            "outline", "#1e1a10");

    /** For Jackson, and the blank {@link #defaults()} fills. */
    private Goblin() {
        super(PROTOTYPE, "goblin");
    }

    /** The prototype: every goblin of the game is made from it. */
    public static Species defaults() {
        return skilled(made(new Goblin(), new Profile(40_000.0, 0.8, 10.0, 0.25, 8.0,
                new Attributes(2.0, 2.2, 5.0, 3.0),
                FIGHTER, new Body(true), BloodColor.RED,
                naturalWeapon(1.5, DamageTypes.BLUDGEONING, 0.25, 1.0))),
                Map.entry("unarmed", 2.0),
                Map.entry("daggers", 1.0),
                Map.entry("dodging", 1.0));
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
