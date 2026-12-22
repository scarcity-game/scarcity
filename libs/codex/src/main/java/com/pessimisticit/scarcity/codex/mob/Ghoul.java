package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.Attributes;
import com.pessimisticit.scarcity.world.model.BloodColor;
import com.pessimisticit.scarcity.world.model.Body;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.mob.Species;
import java.util.Map;

/** The ghoul: a {@link Shambler} of the {@link Undead}. */
public final class Ghoul extends Shambler implements Undead {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "ghoul";

    private static final Map<String, String> COLOURS = colours(
            "skin", "#8a8a96",
            "hair", "#2a2a32",
            "eyes", "#e8e060",
            "primary", "#3e3e48",
            "secondary", "#5a4a5a",
            "limbs", "#32323a",
            "outline", "#101014");

    /** For Jackson, and the blank {@link #defaults()} fills. */
    private Ghoul() {
        super(PROTOTYPE, "ghoul");
    }

    /** The prototype: every ghoul of the game is made from it. */
    public static Species defaults() {
        return skilled(made(new Ghoul(), new Profile(55_000.0, 1.2, 12.0, 0.27, 15.0,
                new Attributes(4.0, 3.5, 7.0, 2.0),
                FIGHTER, new Body(true), BloodColor.BLACK,
                naturalWeapon(3.0, new DamageTypes(0.7, 0.3, 0.0), 0.25, 0.8)),
                new Protection(1.0, 1.0, 1.0)),
                Map.entry("unarmed", 5.0),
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
