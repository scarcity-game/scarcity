package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.BloodColor;
import com.pessimisticit.scarcity.world.model.Body;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.mob.SpeciesProfile;
import java.util.Map;

/** The storm drake: a {@link Drake} of the {@link Reptile}. */
public final class StormDrake extends Drake implements Reptile {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "storm-drake";

    private static final Map<String, String> COLOURS = colours(
            "body", "#3a5a8a",
            "accent", "#e8f0a0",
            "detail", "#243a5e",
            "outline", "#080e18");

    /** For Jackson and {@link SpeciesList}. */
    StormDrake() {
        super(PROTOTYPE, "storm drake");
    }

    @Override
    protected SpeciesProfile profile() {
        return SpeciesProfile.builder()
                .mass(500_000.0)
                .speed(1.7)
                .vision(16.0)
                .radius(0.75)
                .hp(72.0)
                .level(37.0)
                .challenge(0.74)
                .strength(14.0)
                .dexterity(10.0)
                .intelligence(6.0)
                .body(new Body(true))
                .bloodColor(BloodColor.RED)
                .naturalDamage(13.0, new DamageTypes(0.4, 0.6, 0.0))
                .naturalReach(0.6)
                .naturalStrikeTime(1.1)
                .naturalProtection(new Protection(13.0, 11.0, 8.0))
                .skill("unarmed", 15.0)
                .skill("dodging", 7.0)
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
