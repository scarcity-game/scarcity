package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.BloodColor;
import com.pessimisticit.scarcity.world.model.Body;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.mob.SpeciesProfile;
import java.util.Map;

/** The cave bat: a {@link Bat} of the {@link Winged}. */
public final class CaveBat extends Bat implements Winged {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "cave-bat";

    private static final Map<String, String> COLOURS = colours(
            "body", "#6e5a4c",
            "accent", "#d05a44",
            "detail", "#5e4a6e",
            "outline", "#120e0c");

    /** For Jackson and {@link SpeciesList}. */
    CaveBat() {
        super(PROTOTYPE, "cave bat");
    }

    @Override
    protected SpeciesProfile profile() {
        return SpeciesProfile.builder()
                .mass(60.0)
                .speed(2.5)
                .vision(10.0)
                .radius(0.07)
                .hp(2.0)
                .level(1.0)
                .challenge(0.39)
                .strength(0.8)
                .dexterity(10.0)
                .intelligence(1.0)
                .body(new Body(true))
                .bloodColor(BloodColor.RED)
                .naturalDamage(0.65, DamageTypes.PIERCING)
                .naturalReach(0.1)
                .naturalStrikeTime(0.8)
                .skill("unarmed", 1.0)
                .skill("dodging", 4.0)
                .build();
    }

    @Override
    protected String intelligence() {
        return GRAZER;
    }

    @Override
    protected Map<String, String> colours() {
        return COLOURS;
    }
}
