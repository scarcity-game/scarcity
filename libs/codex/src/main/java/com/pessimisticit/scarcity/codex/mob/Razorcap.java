package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.mob.SpeciesProfile;
import java.util.Map;

/** The razorcap: a {@link Fungus} of the {@link Aberration}. */
public final class Razorcap extends Fungus implements Aberration {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "razorcap";

    private static final Map<String, String> COLOURS = colours(
            "body", "#9a4a5a",
            "accent", "#f0c0c8",
            "detail", "#5e2a36",
            "outline", "#1a0a0e");

    /** For Jackson and {@link SpeciesList}. */
    Razorcap() {
        super(PROTOTYPE, "razorcap");
    }

    @Override
    protected SpeciesProfile profile() {
        return SpeciesProfile.builder()
                .mass(8_000.0)
                .speed(0.15)
                .vision(6.0)
                .radius(0.25)
                .hp(9.0)
                .level(3.1)
                .challenge(0.064)
                .strength(2.0)
                .dexterity(1.0)
                .intelligence(1.0)
                .naturalDamage(2.2, DamageTypes.SLASHING)
                .naturalReach(0.25)
                .naturalStrikeTime(1.1)
                .naturalProtection(new Protection(1.0, 1.0, 0.5))
                .skill("unarmed", 2.0)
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
