package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.Attributes;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.mob.Species;
import java.util.Map;

/** The skeleton warrior: a {@link Skeletal} of the {@link Undead}. */
public final class SkeletonWarrior extends Skeletal implements Undead {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "skeleton-warrior";

    private static final Map<String, String> COLOURS = colours(
            "body", "#d0c8b0",
            "accent", "#e85a4a",
            "detail", "#847c68",
            "outline", "#1a1812");

    /** For Jackson, and the blank {@link #defaults()} fills. */
    private SkeletonWarrior() {
        super(PROTOTYPE, "skeleton warrior");
    }

    /** The prototype: every skeleton warrior of the game is made from it. */
    public static Species defaults() {
        return skilled(made(new SkeletonWarrior(), new Profile(11_000.0, 0.75, 10.0, 0.27, 14.0,
                new Attributes(3.5, 4.0, 5.0, 1.0),
                FIGHTER, null, null,
                naturalWeapon(2.0, DamageTypes.BLUDGEONING, 0.25, 1.0)),
                new Protection(1.5, 8.0, 0.0)),
                Map.entry("unarmed", 3.0),
                Map.entry("swords", 4.0),
                Map.entry("shields", 3.0));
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
