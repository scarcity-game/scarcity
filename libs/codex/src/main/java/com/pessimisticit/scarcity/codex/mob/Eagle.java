package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.BloodColor;
import com.pessimisticit.scarcity.world.model.Body;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.mob.SpeciesProfile;
import java.util.Map;

/** The eagle: a {@link Bird} of the {@link Winged}. */
public final class Eagle extends Bird implements Winged {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "eagle";

    private static final Map<String, String> COLOURS = colours(
            "body", "#7a5a3a",
            "accent", "#f0e0b0",
            "detail", "#4a3624",
            "outline", "#18100a");

    /** For Jackson and {@link SpeciesList}. */
    Eagle() {
        super(PROTOTYPE, "eagle");
    }

    @Override
    protected SpeciesProfile profile() {
        return SpeciesProfile.builder()
                .mass(6_000.0)
                .speed(2.5)
                .vision(16.0)
                .radius(0.15)
                .hp(8.0)
                .level(3.9)
                .challenge(0.58)
                .strength(2.0)
                .dexterity(10.0)
                .intelligence(2.0)
                .body(new Body(true))
                .bloodColor(BloodColor.RED)
                .naturalDamage(2.4, new DamageTypes(0.5, 0.5, 0.0))
                .naturalReach(0.15)
                .naturalStrikeTime(0.8)
                .skill("unarmed", 4.0)
                .skill("dodging", 5.0)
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

    /** It is quick to give up. */
    @Override
    public double fleesBelow() {
        return 0.5;
    }
}
