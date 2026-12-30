package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.BloodColor;
import com.pessimisticit.scarcity.world.model.Body;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.mob.SpeciesProfile;
import java.util.Map;

/** The moon wolf: a {@link Canine} of the {@link Beast}s. */
public final class MoonWolf extends Canine implements Beast {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "moon-wolf";

    private static final Map<String, String> COLOURS = colours(
            "body", "#c8ccd8",
            "accent", "#f4f6ff",
            "detail", "#8a90a4",
            "outline", "#1c1e28");

    /** For Jackson and {@link SpeciesList}. */
    MoonWolf() {
        super(PROTOTYPE, "moon wolf");
    }

    @Override
    protected SpeciesProfile profile() {
        return SpeciesProfile.builder()
                .mass(160_000.0)
                .speed(2.0)
                .vision(12.0)
                .radius(0.5)
                .hp(59.6)
                .level(28.0)
                .challenge(0.41)
                .strength(11.8)
                .dexterity(11.7)
                .intelligence(2.0)
                .body(new Body(true))
                .bloodColor(BloodColor.RED)
                .naturalDamage(6.5, new DamageTypes(0.1, 0.9, 0.0))
                .naturalReach(0.35)
                .naturalStrikeTime(0.9)
                .naturalProtection(new Protection(4.3, 3.2, 2.6))
                .skill("unarmed", 12.0)
                .skill("dodging", 7.2)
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
