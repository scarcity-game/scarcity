package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.BloodColor;
import com.pessimisticit.scarcity.world.model.Body;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.mob.SpeciesProfile;
import java.util.Map;

/** The adder: a {@link Serpent} of the {@link Reptile}. */
public final class Adder extends Serpent implements Reptile {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "adder";

    private static final Map<String, String> COLOURS = colours(
            "body", "#7a6a3a",
            "accent", "#2a2418",
            "detail", "#c9b878",
            "outline", "#1a1810");

    /** For Jackson and {@link SpeciesList}. */
    Adder() {
        super(PROTOTYPE, "adder");
    }

    @Override
    protected SpeciesProfile profile() {
        return SpeciesProfile.builder()
                .mass(600.0)
                .speed(1.0)
                .vision(8.0)
                .radius(0.1)
                .hp(3.0)
                .level(1.3)
                .challenge(0.41)
                .strength(1.5)
                .dexterity(7.0)
                .intelligence(1.0)
                .body(new Body(true))
                .bloodColor(BloodColor.RED)
                .naturalDamage(1.1, DamageTypes.PIERCING)
                .naturalReach(0.15)
                .naturalStrikeTime(0.9)
                .naturalProtection(new Protection(0.5, 0.3, 0.2))
                .skill("unarmed", 3.0)
                .skill("dodging", 2.0)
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
