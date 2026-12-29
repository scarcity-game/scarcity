package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.BloodColor;
import com.pessimisticit.scarcity.world.model.Body;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.mob.SpeciesProfile;
import java.util.Map;

/** The great serpent: a {@link Serpent} of the {@link Reptile}. */
public final class GreatSerpent extends Serpent implements Reptile {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "great-serpent";

    private static final Map<String, String> COLOURS = colours(
            "body", "#3a5a48",
            "accent", "#c8b860",
            "detail", "#22382c",
            "outline", "#0a120e");

    /** For Jackson and {@link SpeciesList}. */
    GreatSerpent() {
        super(PROTOTYPE, "great serpent");
    }

    @Override
    protected SpeciesProfile profile() {
        return SpeciesProfile.builder()
                .mass(900_000.0)
                .speed(1.4)
                .vision(14.0)
                .radius(0.9)
                .hp(100.0)
                .level(42.0)
                .challenge(0.74)
                .strength(20.0)
                .dexterity(12.0)
                .intelligence(3.0)
                .body(new Body(true))
                .bloodColor(BloodColor.RED)
                .naturalDamage(16.0, new DamageTypes(0.0, 0.6, 0.4))
                .naturalReach(0.75)
                .naturalStrikeTime(1.1)
                .naturalProtection(new Protection(13.0, 11.0, 10.0))
                .skill("unarmed", 18.0)
                .skill("dodging", 9.0)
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
