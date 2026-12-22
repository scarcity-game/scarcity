package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.Attributes;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.mob.Species;
import java.util.Map;

/** The skeleton knight: a {@link Skeletal} of the {@link Undead}. */
public final class SkeletonKnight extends Skeletal implements Undead {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "skeleton-knight";

    private static final Map<String, String> COLOURS = colours(
            "body", "#c0bca8",
            "accent", "#d83a3a",
            "detail", "#78746a",
            "outline", "#16140e");

    /** For Jackson, and the blank {@link #defaults()} fills. */
    private SkeletonKnight() {
        super(PROTOTYPE, "skeleton knight");
    }

    /** The prototype: every skeleton knight of the game is made from it. */
    public static Species defaults() {
        return skilled(made(new SkeletonKnight(), new Profile(12_000.0, 0.75, 12.0, 0.27, 26.0,
                new Attributes(7.0, 6.0, 5.0, 2.0),
                FIGHTER, null, null,
                naturalWeapon(2.6, DamageTypes.BLUDGEONING, 0.3, 1.0)),
                new Protection(2.0, 9.0, 0.0)),
                Map.entry("unarmed", 4.0),
                Map.entry("swords", 7.0),
                Map.entry("shields", 6.0),
                Map.entry("armour", 4.0));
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
