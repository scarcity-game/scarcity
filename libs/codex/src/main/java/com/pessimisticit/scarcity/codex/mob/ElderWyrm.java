package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.BloodColor;
import com.pessimisticit.scarcity.world.model.Body;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.mob.SpeciesProfile;
import java.util.Map;

/** The elder wyrm: a {@link Dragon} of the {@link Reptile}. */
public final class ElderWyrm extends Dragon implements Reptile {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "elder-wyrm";

    private static final Map<String, String> COLOURS = colours(
            "body", "#2a4a3a",
            "accent", "#f0d878",
            "detail", "#163022",
            "outline", "#040c08");

    /** For Jackson and {@link SpeciesList}. */
    ElderWyrm() {
        super(PROTOTYPE, "elder wyrm");
    }

    @Override
    protected SpeciesProfile profile() {
        return SpeciesProfile.builder()
                .mass(2_500_000.0)
                .speed(1.5)
                .vision(18.0)
                .radius(1.3)
                .hp(150.0)
                .level(52.0)
                .challenge(0.75)
                .strength(24.0)
                .dexterity(11.0)
                .intelligence(16.0)
                .body(new Body(true))
                .bloodColor(BloodColor.RED)
                .naturalDamage(22.0, new DamageTypes(0.5, 0.4, 0.1))
                .naturalReach(0.85)
                .naturalStrikeTime(1.3)
                .naturalProtection(new Protection(21.0, 19.0, 16.0))
                .skill("unarmed", 23.0)
                .skill("dodging", 9.0)
                .build();
    }

    @Override
    protected String intelligence() {
        return PREDATOR;
    }

    @Override
    protected Map<String, String> colours() {
        return COLOURS;
    }
}
