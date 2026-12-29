package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.mob.SpeciesProfile;
import java.util.Map;

/** The abyssal ooze: an {@link Ooze} of the {@link Aberration}. */
public final class AbyssalOoze extends Ooze implements Aberration {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "abyssal-ooze";

    private static final Map<String, String> COLOURS = colours(
            "body", "#2a2440",
            "accent", "#7a68b0",
            "detail", "#161228",
            "outline", "#05040a");

    /** For Jackson and {@link SpeciesList}. */
    AbyssalOoze() {
        super(PROTOTYPE, "abyssal ooze");
    }

    @Override
    protected SpeciesProfile profile() {
        return SpeciesProfile.builder()
                .mass(1_600_000.0)
                .speed(0.5)
                .vision(8.0)
                .radius(1.0)
                .hp(145.0)
                .level(41.0)
                .challenge(0.37)
                .strength(18.0)
                .dexterity(2.0)
                .intelligence(1.0)
                .naturalDamage(17.0, DamageTypes.BLUDGEONING)
                .naturalReach(0.6)
                .naturalStrikeTime(1.2)
                .naturalProtection(new Protection(17.0, 18.0, 6.0))
                .skill("unarmed", 25.0)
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
