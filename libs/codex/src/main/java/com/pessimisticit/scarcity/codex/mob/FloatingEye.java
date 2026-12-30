package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.mob.SpeciesProfile;
import java.util.Map;

/** The floating eye: a {@link Eye} of the {@link Aberration}. */
public final class FloatingEye extends Eye implements Aberration {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "floating-eye";

    private static final Map<String, String> COLOURS = colours(
            "body", "#d6c8b4",
            "accent", "#4f8ac0",
            "detail", "#9a4a40",
            "outline", "#1d1612");

    /** For Jackson and {@link SpeciesList}. */
    FloatingEye() {
        super(PROTOTYPE, "floating eye");
    }

    @Override
    protected SpeciesProfile profile() {
        return SpeciesProfile.builder()
                .mass(3_000.0)
                .speed(0.3)
                .vision(12.0)
                .radius(0.2)
                .hp(5.0)
                .level(1.7)
                .challenge(0.01)
                .strength(0.5)
                .dexterity(2.0)
                .intelligence(2.0)
                .naturalDamage(0.4, DamageTypes.BLUDGEONING)
                .naturalReach(0.2)
                .naturalStrikeTime(1.2)
                .skill("unarmed", 1.0)
                .build();
    }

    @Override
    protected String intelligence() {
        return GRAZER;
    }

    @Override
    public double confrontedWithin() {
        return 1.5;
    }

    @Override
    protected Map<String, String> colours() {
        return COLOURS;
    }
}
