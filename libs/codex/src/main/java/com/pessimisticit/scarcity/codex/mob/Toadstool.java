package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.mob.SpeciesProfile;
import java.util.Map;

/** The toadstool: a {@link Fungus} of the {@link Aberration}. */
public final class Toadstool extends Fungus implements Aberration {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "toadstool";

    private static final Map<String, String> COLOURS = colours(
            "body", "#b04a3a",
            "accent", "#e6d6b0",
            "detail", "#cbbfa6",
            "outline", "#1d120e");

    /** For Jackson and {@link SpeciesList}. */
    Toadstool() {
        super(PROTOTYPE, "toadstool");
    }

    @Override
    protected SpeciesProfile profile() {
        return SpeciesProfile.builder()
                .mass(4_000.0)
                .speed(0.15)
                .vision(6.0)
                .radius(0.2)
                .hp(5.0)
                .level(1.3)
                .challenge(0.057)
                .strength(1.5)
                .dexterity(1.0)
                .intelligence(1.0)
                .naturalDamage(1.1, DamageTypes.BLUDGEONING)
                .naturalReach(0.2)
                .naturalStrikeTime(1.3)
                .naturalProtection(new Protection(0.3, 0.3, 0.6))
                .skill("unarmed", 1.0)
                .build();
    }

    @Override
    protected String intelligence() {
        return MICROBE;
    }

    @Override
    protected Map<String, String> colours() {
        return COLOURS;
    }
}
