package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.mob.SpeciesProfile;
import java.util.List;
import java.util.Map;

/** The magister, who teaches still: a {@link Spectre} of the {@link Undead}. */
public final class Magister extends Spectre implements Undead {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "magister";

    private static final Map<String, String> COLOURS = colours(
            "body", "#4a3a6a",
            "accent", "#d8b0ff",
            "detail", "#2a2040",
            "outline", "#06060e");

    /** For Jackson and {@link SpeciesList}. */
    Magister() {
        super(PROTOTYPE, "magister");
    }

    @Override
    protected SpeciesProfile profile() {
        return SpeciesProfile.builder()
                .mass(100.0)
                .speed(1.3)
                .vision(16.0)
                .radius(0.29)
                .hp(57.8)
                .level(37.0)
                .challenge(0.45)
                .strength(7.7)
                .dexterity(13.7)
                .intelligence(20.0)
                .naturalDamage(9.8, DamageTypes.SLASHING)
                .naturalReach(0.45)
                .naturalStrikeTime(0.9)
                .naturalProtection(new Protection(12.2, 13.3, 10.0))
                .skill("unarmed", 15.7)
                .skill("daggers", 9.0)
                .skill("dodging", 13.5)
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

    @Override
    protected List<String> voices() {
        return List.of("shriek");
    }
}
