package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.BloodColor;
import com.pessimisticit.scarcity.world.model.Body;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.mob.SpeciesProfile;
import java.util.Map;

/** The python: a {@link Serpent} of the {@link Reptile}. */
public final class Python extends Serpent implements Reptile {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "python";

    private static final Map<String, String> COLOURS = colours(
            "body", "#8a7a3a",
            "accent", "#d8c870",
            "detail", "#5a4e24",
            "outline", "#1a160a");

    /** For Jackson and {@link SpeciesList}. */
    Python() {
        super(PROTOTYPE, "python");
    }

    @Override
    protected SpeciesProfile profile() {
        return SpeciesProfile.builder()
                .mass(60_000.0)
                .speed(0.9)
                .vision(8.0)
                .radius(0.3)
                .hp(17.0)
                .level(7.5)
                .challenge(0.18)
                .strength(5.0)
                .dexterity(4.0)
                .intelligence(1.0)
                .body(new Body(true))
                .bloodColor(BloodColor.RED)
                .naturalDamage(3.0, DamageTypes.BLUDGEONING)
                .naturalReach(0.3)
                .naturalStrikeTime(1.4)
                .naturalProtection(new Protection(2.0, 1.0, 1.5))
                .skill("unarmed", 4.0)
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
