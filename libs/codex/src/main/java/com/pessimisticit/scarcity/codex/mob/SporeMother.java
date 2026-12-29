package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.mob.SpeciesProfile;
import java.util.Map;

/** The spore mother, as big as a hut: a {@link Fungus} of the {@link Aberration}. */
public final class SporeMother extends Fungus implements Aberration {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "spore-mother";

    private static final Map<String, String> COLOURS = colours(
            "body", "#7a4a8a",
            "accent", "#e0b8f0",
            "detail", "#4a2a5a",
            "outline", "#1a0a0e");

    /** For Jackson and {@link SpeciesList}. */
    SporeMother() {
        super(PROTOTYPE, "spore-mother");
    }

    @Override
    protected SpeciesProfile profile() {
        return SpeciesProfile.builder()
                .mass(400_000.0)
                .speed(0.15)
                .vision(6.0)
                .radius(0.7)
                .hp(66.8)
                .level(23.0)
                .challenge(0.09)
                .strength(8.1)
                .dexterity(2.0)
                .intelligence(1.0)
                .naturalDamage(7.3, DamageTypes.SLASHING)
                .naturalReach(0.5)
                .naturalStrikeTime(1.1)
                .naturalProtection(new Protection(4.1, 4.1, 2.0))
                .skill("unarmed", 9.9)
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
