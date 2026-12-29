package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.mob.SpeciesProfile;
import java.util.Map;

/** The ochre jelly: an {@link Ooze} of the {@link Aberration}. */
public final class OchreJelly extends Ooze implements Aberration {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "ochre-jelly";

    private static final Map<String, String> COLOURS = colours(
            "body", "#c89a3a",
            "accent", "#f0d880",
            "detail", "#7a5a1e",
            "outline", "#201606");

    /** For Jackson and {@link SpeciesList}. */
    OchreJelly() {
        super(PROTOTYPE, "ochre jelly");
    }

    @Override
    protected SpeciesProfile profile() {
        return SpeciesProfile.builder()
                .mass(120_000.0)
                .speed(0.4)
                .vision(6.0)
                .radius(0.5)
                .hp(28.0)
                .level(11.0)
                .challenge(0.23)
                .strength(7.0)
                .dexterity(1.0)
                .intelligence(1.0)
                .naturalDamage(4.2, DamageTypes.BLUDGEONING)
                .naturalReach(0.35)
                .naturalStrikeTime(1.2)
                .naturalProtection(new Protection(5.0, 6.0, 1.0))
                .skill("unarmed", 4.0)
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
