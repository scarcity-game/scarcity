package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.BloodColor;
import com.pessimisticit.scarcity.world.model.Body;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.mob.SpeciesProfile;
import java.util.Map;

/** The fire drake: a {@link Drake} of the {@link Reptile}. */
public final class FireDrake extends Drake implements Reptile {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "fire-drake";

    private static final Map<String, String> COLOURS = colours(
            "body", "#b8452a",
            "accent", "#f2a838",
            "detail", "#7a2a1a",
            "outline", "#1f0a06");

    /** For Jackson and {@link SpeciesList}. */
    FireDrake() {
        super(PROTOTYPE, "fire drake");
    }

    @Override
    protected SpeciesProfile profile() {
        return SpeciesProfile.builder()
                .mass(600_000.0)
                .speed(1.5)
                .vision(12.0)
                .radius(0.8)
                .hp(40.0)
                .level(20.0)
                .challenge(0.36)
                .strength(9.0)
                .dexterity(7.0)
                .intelligence(5.0)
                .body(new Body(true))
                .bloodColor(BloodColor.RED)
                .naturalDamage(7.0, new DamageTypes(0.5, 0.5, 0.0))
                .naturalReach(0.55)
                .naturalStrikeTime(1.2)
                .naturalProtection(new Protection(8.0, 7.0, 5.0))
                .skill("unarmed", 8.0)
                .skill("dodging", 4.0)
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

    /** It is hard to scare. */
    @Override
    public double fleesBelow() {
        return 0.2;
    }
}
