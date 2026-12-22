package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.Attributes;
import com.pessimisticit.scarcity.world.model.BloodColor;
import com.pessimisticit.scarcity.world.model.Body;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.mob.Species;
import java.util.Map;

/** The orc warrior: a {@link Humanoid} of the {@link Goblinkin}. */
public final class OrcWarrior extends Humanoid implements Goblinkin {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "orc-warrior";

    private static final Map<String, String> COLOURS = colours(
            "skin", "#4e5e40",
            "hair", "#0e0e0a",
            "eyes", "#e8483a",
            "primary", "#4a4036",
            "secondary", "#a03a2a",
            "limbs", "#342c22",
            "outline", "#100c08");

    /** For Jackson, and the blank {@link #defaults()} fills. */
    private OrcWarrior() {
        super(PROTOTYPE, "orc warrior");
    }

    /** The prototype: every orc warrior of the game is made from it. */
    public static Species defaults() {
        return skilled(made(new OrcWarrior(), new Profile(95_000.0, 0.85, 10.0, 0.3, 19.0,
                new Attributes(5.5, 5.0, 5.0, 2.0),
                FIGHTER, new Body(true), BloodColor.RED,
                naturalWeapon(2.6, DamageTypes.BLUDGEONING, 0.25, 1.0)),
                new Protection(0.8, 0.5, 0.6)),
                Map.entry("unarmed", 4.0),
                Map.entry("axes", 5.0),
                Map.entry("swords", 4.0),
                Map.entry("shields", 4.0),
                Map.entry("armour", 2.0),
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
