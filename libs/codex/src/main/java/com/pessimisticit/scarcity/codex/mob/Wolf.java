package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.BloodColor;
import com.pessimisticit.scarcity.world.model.Body;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.mob.SpeciesProfile;
import java.util.Map;

/** The wolf: a {@link Canine} of the {@link Beast}. */
public final class Wolf extends Canine implements Beast {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "wolf";

    private static final Map<String, String> COLOURS = colours(
            "body", "#7a7a82",
            "accent", "#d0d0d8",
            "detail", "#4a4a52",
            "outline", "#141418");

    /** For Jackson and {@link SpeciesList}. */
    Wolf() {
        super(PROTOTYPE, "wolf");
    }

    @Override
    protected SpeciesProfile profile() {
        return SpeciesProfile.builder()
                .mass(40_000.0)
                .speed(1.9)
                .vision(12.0)
                .radius(0.3)
                .hp(10.0)
                .level(3.9)
                .challenge(0.42)
                .strength(3.0)
                .dexterity(8.0)
                .intelligence(2.0)
                .body(new Body(true))
                .bloodColor(BloodColor.RED)
                .naturalDamage(2.6, DamageTypes.PIERCING)
                .naturalReach(0.3)
                .naturalStrikeTime(0.9)
                .naturalProtection(new Protection(0.8, 0.5, 0.5))
                .skill("unarmed", 3.0)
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
}
