package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.Attributes;
import com.pessimisticit.scarcity.world.model.BloodColor;
import com.pessimisticit.scarcity.world.model.Body;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.mob.Species;
import java.util.Map;

/** The cutthroat: a {@link Humanoid} of the {@link Outlaws}. */
public final class Cutthroat extends Humanoid implements Outlaws {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "cutthroat";

    private static final Map<String, String> COLOURS = colours(
            "skin", "#d8b08c",
            "hair", "#3a2a1c",
            "eyes", "#3a2a1a",
            "primary", "#4a4a3a",
            "secondary", "#7a3a2a",
            "limbs", "#3a3428",
            "outline", "#1a140e");

    /** For Jackson, and the blank {@link #defaults()} fills. */
    private Cutthroat() {
        super(PROTOTYPE, "cutthroat");
    }

    /** The prototype: every cutthroat of the game is made from it. */
    public static Species defaults() {
        return skilled(made(new Cutthroat(), new Profile(70_000.0, 1.0, 10.0, 0.27, 10.0,
                new Attributes(2.5, 3.0, 6.0, 3.0),
                FIGHTER, new Body(true), BloodColor.RED,
                naturalWeapon(1.6, DamageTypes.BLUDGEONING, 0.25, 1.0))),
                Map.entry("unarmed", 2.0),
                Map.entry("daggers", 4.0),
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
