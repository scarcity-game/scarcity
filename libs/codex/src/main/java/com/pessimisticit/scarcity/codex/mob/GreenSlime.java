package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.mob.SpeciesProfile;
import java.util.Map;

/** The green slime: a {@link Ooze} of the {@link Aberration}. */
public final class GreenSlime extends Ooze implements Aberration {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "green-slime";

    private static final Map<String, String> COLOURS = colours(
            "body", "#5d9a4a",
            "accent", "#d9e6a0",
            "detail", "#3a5a2e",
            "outline", "#121c0e");

    /** For Jackson and {@link SpeciesList}. */
    GreenSlime() {
        super(PROTOTYPE, "green slime");
    }

    @Override
    protected SpeciesProfile profile() {
        return SpeciesProfile.builder()
                .mass(20_000.0)
                .speed(0.4)
                .vision(6.0)
                .radius(0.3)
                .hp(7.0)
                .level(1.7)
                .challenge(0.047)
                .strength(2.0)
                .dexterity(1.0)
                .intelligence(1.0)
                .naturalDamage(1.5, DamageTypes.BLUDGEONING)
                .naturalReach(0.3)
                .naturalStrikeTime(1.2)
                .naturalProtection(new Protection(1.0, 1.0, 0.0))
                .skill("unarmed", 1.0)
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
