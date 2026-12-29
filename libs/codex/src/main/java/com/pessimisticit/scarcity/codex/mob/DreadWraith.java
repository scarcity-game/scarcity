package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.mob.SpeciesProfile;
import java.util.List;
import java.util.Map;

/** The dread wraith: a {@link Spectre} of the {@link Undead}. */
public final class DreadWraith extends Spectre implements Undead {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "dread-wraith";

    private static final Map<String, String> COLOURS = colours(
            "body", "#3a3a58",
            "accent", "#40e0d8",
            "detail", "#1c1c30",
            "outline", "#06060e");

    /** For Jackson and {@link SpeciesList}. */
    DreadWraith() {
        super(PROTOTYPE, "dread wraith");
    }

    @Override
    protected SpeciesProfile profile() {
        return SpeciesProfile.builder()
                .mass(100.0)
                .speed(1.3)
                .vision(16.0)
                .radius(0.29)
                .hp(50.0)
                .level(32.0)
                .challenge(0.57)
                .strength(7.0)
                .dexterity(13.0)
                .intelligence(12.0)
                .naturalDamage(9.0, DamageTypes.SLASHING)
                .naturalReach(0.45)
                .naturalStrikeTime(0.9)
                .naturalProtection(new Protection(11.0, 12.0, 9.0))
                .skill("unarmed", 14.0)
                .skill("daggers", 8.0)
                .skill("dodging", 12.0)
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
