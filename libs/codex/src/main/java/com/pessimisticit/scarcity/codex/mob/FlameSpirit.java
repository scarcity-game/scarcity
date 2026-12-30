package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.mob.SpeciesProfile;
import java.util.List;
import java.util.Map;

/** The flame spirit: a {@link Spectre} of the {@link Demonic}. */
public final class FlameSpirit extends Spectre implements Demonic {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "flame-spirit";

    private static final Map<String, String> COLOURS = colours(
            "body", "#d8602a",
            "accent", "#ffe08a",
            "detail", "#8a2a14",
            "outline", "#2a0c06");

    /** For Jackson and {@link SpeciesList}. */
    FlameSpirit() {
        super(PROTOTYPE, "flame spirit");
    }

    @Override
    protected SpeciesProfile profile() {
        return SpeciesProfile.builder()
                .mass(100.0)
                .speed(1.3)
                .vision(16.0)
                .radius(0.29)
                .hp(53.1)
                .level(34.0)
                .challenge(0.45)
                .strength(7.3)
                .dexterity(13.3)
                .intelligence(12.0)
                .naturalDamage(9.3, DamageTypes.SLASHING)
                .naturalReach(0.45)
                .naturalStrikeTime(0.9)
                .naturalProtection(new Protection(11.5, 12.5, 9.4))
                .skill("unarmed", 14.7)
                .skill("daggers", 8.4)
                .skill("dodging", 12.6)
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
