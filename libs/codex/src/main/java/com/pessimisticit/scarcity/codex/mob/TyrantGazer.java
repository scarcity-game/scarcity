package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.mob.SpeciesProfile;
import java.util.Map;

/** The tyrant gazer: an {@link Eye} of the {@link Aberration}. */
public final class TyrantGazer extends Eye implements Aberration {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "tyrant-gazer";

    private static final Map<String, String> COLOURS = colours(
            "body", "#6a2438",
            "accent", "#f0e070",
            "detail", "#3e1420",
            "outline", "#12060a");

    /** For Jackson and {@link SpeciesList}. */
    TyrantGazer() {
        super(PROTOTYPE, "tyrant gazer");
    }

    @Override
    protected SpeciesProfile profile() {
        return SpeciesProfile.builder()
                .mass(500_000.0)
                .speed(0.8)
                .vision(24.0)
                .radius(0.8)
                .hp(118.0)
                .level(50.0)
                .challenge(0.75)
                .strength(12.0)
                .dexterity(16.0)
                .intelligence(22.0)
                .naturalDamage(15.0, new DamageTypes(0.0, 0.5, 0.5))
                .naturalReach(0.7)
                .naturalStrikeTime(0.9)
                .naturalProtection(new Protection(14.0, 14.0, 13.0))
                .skill("unarmed", 22.0)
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
}
