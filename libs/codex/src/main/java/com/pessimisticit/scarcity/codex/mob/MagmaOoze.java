package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.mob.SpeciesProfile;
import java.util.Map;

/** The magma ooze: an {@link Ooze} of the {@link Aberration}. */
public final class MagmaOoze extends Ooze implements Aberration {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "magma-ooze";

    private static final Map<String, String> COLOURS = colours(
            "body", "#a83a18",
            "accent", "#ffc04a",
            "detail", "#5a1c10",
            "outline", "#1a0804");

    /** For Jackson and {@link SpeciesList}. */
    MagmaOoze() {
        super(PROTOTYPE, "magma ooze");
    }

    @Override
    protected SpeciesProfile profile() {
        return SpeciesProfile.builder()
                .mass(300_000.0)
                .speed(0.4)
                .vision(6.0)
                .radius(0.6)
                .hp(48.6)
                .level(22.0)
                .challenge(0.09)
                .strength(10.0)
                .dexterity(1.1)
                .intelligence(1.0)
                .naturalDamage(6.0, DamageTypes.BLUDGEONING)
                .naturalReach(0.45)
                .naturalStrikeTime(1.2)
                .naturalProtection(new Protection(8.9, 10.0, 2.2))
                .skill("unarmed", 6.7)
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
