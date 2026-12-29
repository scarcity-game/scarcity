package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.BloodColor;
import com.pessimisticit.scarcity.world.model.Body;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.mob.SpeciesProfile;
import java.util.Map;

/** The crocodile: a {@link Lizard} of the {@link Reptile}. */
public final class Crocodile extends Lizard implements Reptile {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "crocodile";

    private static final Map<String, String> COLOURS = colours(
            "body", "#4a6a4a",
            "accent", "#c8d8a0",
            "detail", "#2e4430",
            "outline", "#0c140c");

    /** For Jackson and {@link SpeciesList}. */
    Crocodile() {
        super(PROTOTYPE, "crocodile");
    }

    @Override
    protected SpeciesProfile profile() {
        return SpeciesProfile.builder()
                .mass(250_000.0)
                .speed(0.9)
                .vision(8.0)
                .radius(0.55)
                .hp(26.0)
                .level(11.0)
                .challenge(0.26)
                .strength(7.0)
                .dexterity(3.0)
                .intelligence(1.0)
                .body(new Body(true))
                .bloodColor(BloodColor.RED)
                .naturalDamage(5.0, new DamageTypes(0.0, 0.8, 0.2))
                .naturalReach(0.4)
                .naturalStrikeTime(1.5)
                .naturalProtection(new Protection(5.0, 4.0, 3.0))
                .skill("unarmed", 5.0)
                .skill("dodging", 1.0)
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
