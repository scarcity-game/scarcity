package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.Attributes;
import com.pessimisticit.scarcity.world.model.BloodColor;
import com.pessimisticit.scarcity.world.model.Body;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.mob.Species;
import java.util.Map;

/** The goblin warrior: a {@link Humanoid} of the {@link Goblinkin}. */
public final class GoblinWarrior extends Humanoid implements Goblinkin {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "goblin-warrior";

    private static final Map<String, String> COLOURS = colours(
            "skin", "#6f8f3e",
            "hair", "#2a2616",
            "eyes", "#d9a53a",
            "primary", "#4a4a52",
            "secondary", "#8c3f2a",
            "limbs", "#46382a",
            "outline", "#1c180e");

    /** For Jackson, and the blank {@link #defaults()} fills. */
    private GoblinWarrior() {
        super(PROTOTYPE, "goblin warrior");
    }

    /** The prototype: every goblin warrior of the game is made from it. */
    public static Species defaults() {
        return skilled(made(new GoblinWarrior(), new Profile(50_000.0, 0.85, 10.0, 0.27, 14.0,
                new Attributes(3.5, 3.5, 5.0, 3.0),
                FIGHTER, new Body(true), BloodColor.RED,
                naturalWeapon(1.8, DamageTypes.BLUDGEONING, 0.25, 1.0))),
                Map.entry("unarmed", 3.0),
                Map.entry("swords", 3.0),
                Map.entry("spears", 2.0),
                Map.entry("shields", 2.0),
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
