package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.BloodColor;
import com.pessimisticit.scarcity.world.model.Body;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.mob.SpeciesProfile;
import java.util.Map;

/** The basilisk: a {@link Lizard} of the {@link Reptile}. */
public final class Basilisk extends Lizard implements Reptile {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "basilisk";

    private static final Map<String, String> COLOURS = colours(
            "body", "#6a5a3a",
            "accent", "#d8a040",
            "detail", "#443a24",
            "outline", "#140e06");

    /** For Jackson and {@link SpeciesList}. */
    Basilisk() {
        super(PROTOTYPE, "basilisk");
    }

    @Override
    protected SpeciesProfile profile() {
        return SpeciesProfile.builder()
                .mass(200_000.0)
                .speed(1.1)
                .vision(10.0)
                .radius(0.5)
                .hp(32.0)
                .level(16.0)
                .challenge(0.27)
                .strength(7.0)
                .dexterity(5.0)
                .intelligence(2.0)
                .body(new Body(true))
                .bloodColor(BloodColor.GREEN)
                .naturalDamage(5.5, new DamageTypes(0.2, 0.8, 0.0))
                .naturalReach(0.4)
                .naturalStrikeTime(1.3)
                .naturalProtection(new Protection(7.0, 6.0, 4.0))
                .skill("unarmed", 6.0)
                .skill("dodging", 3.0)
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

    /** It is hard to scare. */
    @Override
    public double fleesBelow() {
        return 0.2;
    }
}
