package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.Attributes;
import com.pessimisticit.scarcity.world.model.BloodColor;
import com.pessimisticit.scarcity.world.model.Body;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.mob.Species;
import java.util.Map;

/** The goblin chief: a {@link Humanoid} of the {@link Goblinkin}. */
public final class GoblinChief extends Humanoid implements Goblinkin {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "goblin-chief";

    private static final Map<String, String> COLOURS = colours(
            "skin", "#5f8a34",
            "hair", "#1a1a10",
            "eyes", "#e8c040",
            "primary", "#5a2a22",
            "secondary", "#d8a030",
            "limbs", "#3a2e22",
            "outline", "#16120a");

    /** For Jackson, and the blank {@link #defaults()} fills. */
    private GoblinChief() {
        super(PROTOTYPE, "goblin chief");
    }

    /** The prototype: every goblin chief of the game is made from it. */
    public static Species defaults() {
        return skilled(made(new GoblinChief(), new Profile(60_000.0, 0.85, 12.0, 0.28, 24.0,
                new Attributes(6.0, 5.0, 6.0, 4.0),
                FIGHTER, new Body(true), BloodColor.RED,
                naturalWeapon(2.2, DamageTypes.BLUDGEONING, 0.25, 1.0)),
                new Protection(0.5, 0.3, 0.5)),
                Map.entry("unarmed", 4.0),
                Map.entry("axes", 5.0),
                Map.entry("swords", 3.0),
                Map.entry("shields", 4.0),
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
