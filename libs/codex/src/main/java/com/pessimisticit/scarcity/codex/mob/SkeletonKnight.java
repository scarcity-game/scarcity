package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.mob.SpeciesProfile;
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

    /** For Jackson and {@link SpeciesList}. */
    SkeletonKnight() {
        super(PROTOTYPE, "skeleton knight");
    }

    @Override
    protected SpeciesProfile profile() {
        return SpeciesProfile.builder()
                .mass(12_000.0)
                .speed(0.75)
                .vision(12.0)
                .radius(0.27)
                .hp(26.0)
                .level(11.0)
                .challenge(0.54)
                .strength(6.0)
                .dexterity(5.0)
                .intelligence(2.0)
                .naturalDamage(2.6, DamageTypes.BLUDGEONING)
                .naturalReach(0.3)
                .naturalStrikeTime(1.0)
                .naturalProtection(new Protection(2.0, 9.0, 0.0))
                .skill("unarmed", 4.0)
                .skill("swords", 7.0)
                .skill("shields", 6.0)
                .skill("armour", 4.0)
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
