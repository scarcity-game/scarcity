package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.mob.SpeciesProfile;
import java.util.Map;

/** The death cap: a {@link Fungus} of the {@link Aberration}. */
public final class DeathCap extends Fungus implements Aberration {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "death-cap";

    private static final Map<String, String> COLOURS = colours(
            "body", "#c8ccb0",
            "accent", "#f0f0e0",
            "detail", "#7a8a5a",
            "outline", "#1a0a0e");

    /** For Jackson and {@link SpeciesList}. */
    DeathCap() {
        super(PROTOTYPE, "death-cap");
    }

    @Override
    protected SpeciesProfile profile() {
        return SpeciesProfile.builder()
                .mass(30_000.0)
                .speed(0.15)
                .vision(6.0)
                .radius(0.35)
                .hp(34.8)
                .level(12.0)
                .challenge(0.09)
                .strength(5.2)
                .dexterity(1.6)
                .intelligence(1.0)
                .naturalDamage(5.0, DamageTypes.SLASHING)
                .naturalReach(0.25)
                .naturalStrikeTime(1.1)
                .naturalProtection(new Protection(2.6, 2.6, 1.3))
                .skill("unarmed", 5.9)
                .build();
    }

    @Override
    protected String intelligence() {
        return MICROBE;
    }

    @Override
    protected Map<String, String> colours() {
        return COLOURS;
    }
}
