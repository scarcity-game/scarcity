package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.mob.SpeciesProfile;
import java.util.Map;

/** The grey ooze: an {@link Ooze} of the {@link Aberration}. */
public final class GreyOoze extends Ooze implements Aberration {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "grey-ooze";

    private static final Map<String, String> COLOURS = colours(
            "body", "#8a8e92",
            "accent", "#d0d4d8",
            "detail", "#585c60",
            "outline", "#16181a");

    /** For Jackson and {@link SpeciesList}. */
    GreyOoze() {
        super(PROTOTYPE, "grey ooze");
    }

    @Override
    protected SpeciesProfile profile() {
        return SpeciesProfile.builder()
                .mass(40_000.0)
                .speed(0.35)
                .vision(6.0)
                .radius(0.35)
                .hp(15.0)
                .level(4.8)
                .challenge(0.18)
                .strength(4.0)
                .dexterity(1.0)
                .intelligence(1.0)
                .naturalDamage(2.5, DamageTypes.BLUDGEONING)
                .naturalReach(0.3)
                .naturalStrikeTime(1.3)
                .naturalProtection(new Protection(3.0, 4.0, 0.5))
                .skill("unarmed", 2.0)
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
