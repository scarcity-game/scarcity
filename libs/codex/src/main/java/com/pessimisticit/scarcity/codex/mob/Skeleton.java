package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.mob.SpeciesProfile;
import java.util.Map;

/** The skeleton: a {@link Skeletal} of the {@link Undead}. */
public final class Skeleton extends Skeletal implements Undead {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "skeleton";

    private static final Map<String, String> COLOURS = colours(
            "body", "#d8d0bc",
            "accent", "#5fd0c0",
            "detail", "#8a8270",
            "outline", "#1d1a14");

    /** For Jackson and {@link SpeciesList}. */
    Skeleton() {
        super(PROTOTYPE, "skeleton");
    }

    @Override
    protected SpeciesProfile profile() {
        return SpeciesProfile.builder()
                .mass(9_000.0)
                .speed(0.7)
                .vision(10.0)
                .radius(0.25)
                .hp(6.0)
                .level(1.5)
                .challenge(0.45)
                .strength(2.0)
                .dexterity(4.0)
                .intelligence(1.0)
                .naturalDamage(1.5, DamageTypes.BLUDGEONING)
                .naturalReach(0.25)
                .naturalStrikeTime(1.0)
                .naturalProtection(new Protection(1.0, 6.0, 0.0))
                .skill("unarmed", 2.0)
                .skill("swords", 2.0)
                .skill("shields", 1.0)
                .build();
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
