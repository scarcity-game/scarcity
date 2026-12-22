package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.Attributes;
import com.pessimisticit.scarcity.world.model.BloodColor;
import com.pessimisticit.scarcity.world.model.Body;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.mob.Species;
import java.util.Map;

/** The bandit: a {@link Humanoid} of the {@link Outlaws}. */
public final class Bandit extends Humanoid implements Outlaws {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "bandit";

    private static final Map<String, String> COLOURS = colours(
            "skin", "#d0a888",
            "hair", "#2a2018",
            "eyes", "#2a3a4a",
            "primary", "#5a4a32",
            "secondary", "#3a5a6a",
            "limbs", "#3e3428",
            "outline", "#16120c");

    /** For Jackson, and the blank {@link #defaults()} fills. */
    private Bandit() {
        super(PROTOTYPE, "bandit");
    }

    /** The prototype: every bandit of the game is made from it. */
    public static Species defaults() {
        return skilled(made(new Bandit(), new Profile(75_000.0, 0.95, 10.0, 0.28, 15.0,
                new Attributes(4.0, 4.5, 5.0, 3.0),
                FIGHTER, new Body(true), BloodColor.RED,
                naturalWeapon(1.8, DamageTypes.BLUDGEONING, 0.25, 1.0))),
                Map.entry("unarmed", 3.0),
                Map.entry("swords", 4.0),
                Map.entry("shields", 3.0),
                Map.entry("armour", 1.0),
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
