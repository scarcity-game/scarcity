package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.Attributes;
import com.pessimisticit.scarcity.world.model.BloodColor;
import com.pessimisticit.scarcity.world.model.Body;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.mob.Species;
import java.util.Map;

/** The wight: a {@link Humanoid} of the {@link Undead}. */
public final class Wight extends Humanoid implements Undead {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "wight";

    private static final Map<String, String> COLOURS = colours(
            "skin", "#a8b0b8",
            "hair", "#d0d4d8",
            "eyes", "#58e0d0",
            "primary", "#2e3a4a",
            "secondary", "#8a98a8",
            "limbs", "#2a3240",
            "outline", "#0c1018");

    /** For Jackson, and the blank {@link #defaults()} fills. */
    private Wight() {
        super(PROTOTYPE, "wight");
    }

    /** The prototype: every wight of the game is made from it. */
    public static Species defaults() {
        return skilled(made(new Wight(), new Profile(70_000.0, 0.9, 12.0, 0.27, 32.0,
                new Attributes(9.0, 6.0, 6.0, 7.0),
                FIGHTER, new Body(true), BloodColor.BLACK,
                naturalWeapon(3.5, new DamageTypes(0.5, 0.1, 0.4), 0.25, 1.0)),
                new Protection(3.0, 5.0, 2.0)),
                Map.entry("unarmed", 6.0),
                Map.entry("swords", 8.0),
                Map.entry("shields", 5.0),
                Map.entry("armour", 5.0),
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
