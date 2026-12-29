package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.mob.SpeciesProfile;
import java.util.Map;

/** The black pudding: an {@link Ooze} of the {@link Aberration}. */
public final class BlackPudding extends Ooze implements Aberration {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "black-pudding";

    private static final Map<String, String> COLOURS = colours(
            "body", "#3a3a42",
            "accent", "#8a8aa0",
            "detail", "#22222a",
            "outline", "#08080c");

    /** For Jackson and {@link SpeciesList}. */
    BlackPudding() {
        super(PROTOTYPE, "black pudding");
    }

    @Override
    protected SpeciesProfile profile() {
        return SpeciesProfile.builder()
                .mass(300_000.0)
                .speed(0.4)
                .vision(6.0)
                .radius(0.6)
                .hp(42.0)
                .level(19.0)
                .challenge(0.092)
                .strength(9.0)
                .dexterity(1.0)
                .intelligence(1.0)
                .naturalDamage(5.5, DamageTypes.BLUDGEONING)
                .naturalReach(0.45)
                .naturalStrikeTime(1.2)
                .naturalProtection(new Protection(8.0, 9.0, 2.0))
                .skill("unarmed", 6.0)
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
