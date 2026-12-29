package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.BloodColor;
import com.pessimisticit.scarcity.world.model.Body;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.mob.SpeciesProfile;
import java.util.Map;

/** The night panther: a {@link Feline} of the {@link Beast}. */
public final class NightPanther extends Feline implements Beast {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "night-panther";

    private static final Map<String, String> COLOURS = colours(
            "body", "#16161e",
            "accent", "#a860f0",
            "detail", "#0c0c12",
            "outline", "#020204");

    /** For Jackson and {@link SpeciesList}. */
    NightPanther() {
        super(PROTOTYPE, "night panther");
    }

    @Override
    protected SpeciesProfile profile() {
        return SpeciesProfile.builder()
                .mass(150_000.0)
                .speed(2.4)
                .vision(16.0)
                .radius(0.45)
                .hp(54.0)
                .level(34.0)
                .challenge(0.81)
                .strength(11.0)
                .dexterity(17.0)
                .intelligence(3.0)
                .body(new Body(true))
                .bloodColor(BloodColor.RED)
                .naturalDamage(8.8, new DamageTypes(0.7, 0.3, 0.0))
                .naturalReach(0.4)
                .naturalStrikeTime(0.75)
                .naturalProtection(new Protection(6.0, 5.0, 5.0))
                .skill("unarmed", 15.0)
                .skill("dodging", 14.0)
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
