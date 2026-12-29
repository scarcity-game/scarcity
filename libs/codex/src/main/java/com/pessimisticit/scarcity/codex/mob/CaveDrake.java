package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.BloodColor;
import com.pessimisticit.scarcity.world.model.Body;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.mob.SpeciesProfile;
import java.util.Map;

/** The cave drake: a {@link Drake} of the {@link Reptile}. */
public final class CaveDrake extends Drake implements Reptile {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "cave-drake";

    private static final Map<String, String> COLOURS = colours(
            "body", "#5a6a7a",
            "accent", "#c8d8e8",
            "detail", "#3a4654",
            "outline", "#10141a");

    /** For Jackson and {@link SpeciesList}. */
    CaveDrake() {
        super(PROTOTYPE, "cave drake");
    }

    @Override
    protected SpeciesProfile profile() {
        return SpeciesProfile.builder()
                .mass(300_000.0)
                .speed(1.3)
                .vision(10.0)
                .radius(0.6)
                .hp(28.0)
                .level(12.0)
                .challenge(0.48)
                .strength(6.5)
                .dexterity(6.0)
                .intelligence(4.0)
                .body(new Body(true))
                .bloodColor(BloodColor.RED)
                .naturalDamage(5.0, new DamageTypes(0.4, 0.6, 0.0))
                .naturalReach(0.45)
                .naturalStrikeTime(1.2)
                .naturalProtection(new Protection(6.0, 5.0, 3.0))
                .skill("unarmed", 6.0)
                .skill("dodging", 3.0)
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
