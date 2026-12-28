package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.BloodColor;
import com.pessimisticit.scarcity.world.model.Body;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.mob.SpeciesProfile;
import java.util.Map;

/** The mouse: a {@link Rodent} of the {@link Vermin}. */
public final class Mouse extends Rodent implements Vermin {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "mouse";

    private static final Map<String, String> COLOURS = colours(
            "body", "#9a8c7c",
            "accent", "#d9a3a0",
            "detail", "#cbbfae",
            "outline", "#2a221b");

    /** For Jackson and {@link SpeciesList}. */
    Mouse() {
        super(PROTOTYPE, "mouse");
    }

    @Override
    protected SpeciesProfile profile() {
        return SpeciesProfile.builder()
                .mass(20.0)
                .speed(0.5)
                .vision(10.0)
                .radius(0.04)
                .hp(3.0)
                .level(1.0)
                .challenge(0.01)
                .strength(0.5)
                .dexterity(4.0)
                .intelligence(1.0)
                .actions("step", "wait")
                .body(new Body(true))
                .bloodColor(BloodColor.RED)
                .naturalDamage(0.45, DamageTypes.PIERCING)
                .naturalReach(0.05)
                .naturalStrikeTime(0.9)
                .skill("dodging", 2.0)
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
