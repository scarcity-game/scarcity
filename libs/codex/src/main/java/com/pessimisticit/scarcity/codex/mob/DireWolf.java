package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.BloodColor;
import com.pessimisticit.scarcity.world.model.Body;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.mob.SpeciesProfile;
import java.util.Map;

/** The dire wolf: a {@link Canine} of the {@link Beast}. */
public final class DireWolf extends Canine implements Beast {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "dire-wolf";

    private static final Map<String, String> COLOURS = colours(
            "body", "#4a4a52",
            "accent", "#a8a8b8",
            "detail", "#2a2a32",
            "outline", "#0c0c10");

    /** For Jackson and {@link SpeciesList}. */
    DireWolf() {
        super(PROTOTYPE, "dire wolf");
    }

    @Override
    protected SpeciesProfile profile() {
        return SpeciesProfile.builder()
                .mass(90_000.0)
                .speed(2.0)
                .vision(12.0)
                .radius(0.4)
                .hp(20.0)
                .level(9.4)
                .challenge(0.38)
                .strength(5.5)
                .dexterity(8.0)
                .intelligence(2.0)
                .body(new Body(true))
                .bloodColor(BloodColor.RED)
                .naturalDamage(3.4, new DamageTypes(0.1, 0.9, 0.0))
                .naturalReach(0.35)
                .naturalStrikeTime(0.9)
                .naturalProtection(new Protection(2.0, 1.5, 1.2))
                .skill("unarmed", 5.0)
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
