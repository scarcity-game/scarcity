package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.Attributes;
import com.pessimisticit.scarcity.world.model.BloodColor;
import com.pessimisticit.scarcity.world.model.Body;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.mob.Species;
import java.util.Map;

/** The zombie: a {@link Shambler} of the {@link Undead}. */
public final class Zombie extends Shambler implements Undead {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "zombie";

    private static final Map<String, String> COLOURS = colours(
            "skin", "#7f8a6a",
            "hair", "#3a3a2a",
            "eyes", "#c8c8a0",
            "primary", "#4a4a3e",
            "secondary", "#5a5a48",
            "limbs", "#3a3a2e",
            "outline", "#14140c");

    /** For Jackson, and the blank {@link #defaults()} fills. */
    private Zombie() {
        super(PROTOTYPE, "zombie");
    }

    /** The prototype: every zombie of the game is made from it. */
    public static Species defaults() {
        return skilled(made(new Zombie(), new Profile(70_000.0, 0.4, 8.0, 0.27, 18.0,
                new Attributes(2.0, 4.0, 2.0, 0.5),
                FIGHTER, new Body(true), BloodColor.BLACK,
                naturalWeapon(2.2, new DamageTypes(0.3, 0.0, 0.7), 0.25, 1.5)),
                new Protection(1.5, 2.5, 2.0)),
                Map.entry("unarmed", 3.0),
                Map.entry("clubs", 1.0));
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
