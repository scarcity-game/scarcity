package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.BloodColor;
import com.pessimisticit.scarcity.world.model.Body;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.mob.SpeciesProfile;
import java.util.Map;

/** The giant lizard: a {@link Lizard} of the {@link Reptile}. */
public final class GiantLizard extends Lizard implements Reptile {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "giant-lizard";

    private static final Map<String, String> COLOURS = colours(
            "body", "#6a8a3a",
            "accent", "#c8d860",
            "detail", "#44602a",
            "outline", "#101a08");

    /** For Jackson and {@link SpeciesList}. */
    GiantLizard() {
        super(PROTOTYPE, "giant lizard");
    }

    @Override
    protected SpeciesProfile profile() {
        return SpeciesProfile.builder()
                .mass(25_000.0)
                .speed(1.0)
                .vision(8.0)
                .radius(0.3)
                .hp(12.0)
                .level(3.0)
                .challenge(0.48)
                .strength(3.5)
                .dexterity(4.0)
                .intelligence(1.0)
                .body(new Body(true))
                .bloodColor(BloodColor.RED)
                .naturalDamage(2.2, new DamageTypes(0.2, 0.8, 0.0))
                .naturalReach(0.25)
                .naturalStrikeTime(1.1)
                .naturalProtection(new Protection(2.5, 2.0, 1.5))
                .skill("unarmed", 3.0)
                .skill("dodging", 1.0)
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
