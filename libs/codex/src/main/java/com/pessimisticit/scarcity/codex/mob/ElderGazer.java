package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.mob.SpeciesProfile;
import java.util.Map;

/** The elder gazer: a {@link Eye} of the {@link Aberration}. */
public final class ElderGazer extends Eye implements Aberration {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "elder-gazer";

    private static final Map<String, String> COLOURS = colours(
            "body", "#5a3a6a",
            "accent", "#f0d050",
            "detail", "#38224a",
            "outline", "#100818");

    /** For Jackson and {@link SpeciesList}. */
    ElderGazer() {
        super(PROTOTYPE, "elder gazer");
    }

    @Override
    protected SpeciesProfile profile() {
        return SpeciesProfile.builder()
                .mass(60_000.0)
                .speed(0.6)
                .vision(16.0)
                .radius(0.5)
                .hp(56.0)
                .level(26.0)
                .challenge(0.51)
                .strength(5.0)
                .dexterity(9.0)
                .intelligence(12.0)
                .naturalDamage(7.5, new DamageTypes(0.0, 0.5, 0.5))
                .naturalReach(0.45)
                .naturalStrikeTime(1.0)
                .naturalProtection(new Protection(5.0, 5.0, 5.0))
                .skill("unarmed", 12.0)
                .skill("dodging", 7.0)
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
