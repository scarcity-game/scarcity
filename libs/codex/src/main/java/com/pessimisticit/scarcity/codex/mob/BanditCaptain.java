package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.Attributes;
import com.pessimisticit.scarcity.world.model.BloodColor;
import com.pessimisticit.scarcity.world.model.Body;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.mob.Species;
import java.util.Map;

/** The bandit captain: a {@link Humanoid} of the {@link Outlaws}. */
public final class BanditCaptain extends Humanoid implements Outlaws {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "bandit-captain";

    private static final Map<String, String> COLOURS = colours(
            "skin", "#c89a78",
            "hair", "#1a1410",
            "eyes", "#2a3a3a",
            "primary", "#2a3a5a",
            "secondary", "#c8a040",
            "limbs", "#2e2a26",
            "outline", "#0e0c08");

    /** For Jackson, and the blank {@link #defaults()} fills. */
    private BanditCaptain() {
        super(PROTOTYPE, "bandit captain");
    }

    /** The prototype: every bandit captain of the game is made from it. */
    public static Species defaults() {
        return skilled(made(new BanditCaptain(), new Profile(85_000.0, 0.95, 12.0, 0.28, 26.0,
                new Attributes(7.5, 6.0, 6.0, 5.0),
                FIGHTER, new Body(true), BloodColor.RED,
                naturalWeapon(2.4, DamageTypes.BLUDGEONING, 0.25, 1.0))),
                Map.entry("unarmed", 4.0),
                Map.entry("swords", 8.0),
                Map.entry("shields", 5.0),
                Map.entry("armour", 3.0),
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
