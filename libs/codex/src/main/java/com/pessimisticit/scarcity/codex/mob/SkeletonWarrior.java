package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.mob.SpeciesProfile;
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

    /** For Jackson and {@link SpeciesList}. */
    SkeletonWarrior() {
        super(PROTOTYPE, "skeleton warrior");
    }

    @Override
    protected SpeciesProfile profile() {
        return SpeciesProfile.builder()
                .mass(11_000.0)
                .speed(0.75)
                .vision(10.0)
                .radius(0.27)
                .hp(14.0)
                .level(4.8)
                .challenge(0.29)
                .strength(4.0)
                .dexterity(5.0)
                .intelligence(1.0)
                .naturalDamage(2.0, DamageTypes.BLUDGEONING)
                .naturalReach(0.25)
                .naturalStrikeTime(1.0)
                .naturalProtection(new Protection(1.5, 8.0, 0.0))
                .skill("unarmed", 3.0)
                .skill("swords", 4.0)
                .skill("shields", 3.0)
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
