package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.BloodColor;
import com.pessimisticit.scarcity.world.model.Body;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.mob.SpeciesProfile;
import java.util.Map;

/** The giant bat: a {@link Bat} of the {@link Winged}. */
public final class GiantBat extends Bat implements Winged {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "giant-bat";

    private static final Map<String, String> COLOURS = colours(
            "body", "#5a4a6a",
            "accent", "#c8a8e0",
            "detail", "#352c40",
            "outline", "#0e0a12");

    /** For Jackson and {@link SpeciesList}. */
    GiantBat() {
        super(PROTOTYPE, "giant bat");
    }

    @Override
    protected SpeciesProfile profile() {
        return SpeciesProfile.builder()
                .mass(15_000.0)
                .speed(2.5)
                .vision(12.0)
                .radius(0.25)
                .hp(11.0)
                .level(4.8)
                .challenge(0.4)
                .strength(2.5)
                .dexterity(9.0)
                .intelligence(1.0)
                .body(new Body(true))
                .bloodColor(BloodColor.RED)
                .naturalDamage(2.4, DamageTypes.PIERCING)
                .naturalReach(0.15)
                .naturalStrikeTime(0.8)
                .skill("unarmed", 3.0)
                .skill("dodging", 5.0)
                .build();
    }

    @Override
    protected String intelligence() {
        return GRAZER;
    }

    @Override
    public double confrontedWithin() {
        return 3.0;
    }

    @Override
    protected Map<String, String> colours() {
        return COLOURS;
    }
}
