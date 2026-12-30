package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.BloodColor;
import com.pessimisticit.scarcity.world.model.Body;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.mob.SpeciesProfile;
import java.util.Map;

/** The giant newt: a {@link Lizard} of the {@link Reptile}. */
public final class GiantNewt extends Lizard implements Reptile {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "giant-newt";

    private static final Map<String, String> COLOURS = colours(
            "body", "#d0742e",
            "accent", "#e8d24a",
            "detail", "#4a5a30",
            "outline", "#1b1c10");

    /** For Jackson and {@link SpeciesList}. */
    GiantNewt() {
        super(PROTOTYPE, "giant newt");
    }

    @Override
    protected SpeciesProfile profile() {
        return SpeciesProfile.builder()
                .mass(2_000.0)
                .speed(0.9)
                .vision(8.0)
                .radius(0.15)
                .hp(4.0)
                .level(1.3)
                .challenge(0.097)
                .strength(1.5)
                .dexterity(5.0)
                .intelligence(1.0)
                .body(new Body(true))
                .bloodColor(BloodColor.RED)
                .naturalDamage(1.1, DamageTypes.PIERCING)
                .naturalReach(0.2)
                .naturalStrikeTime(1.0)
                .naturalProtection(new Protection(0.5, 0.3, 0.2))
                .skill("unarmed", 1.0)
                .skill("dodging", 1.0)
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
    public boolean timid() {
        return true;
    }

    @Override
    protected Map<String, String> colours() {
        return COLOURS;
    }
}
