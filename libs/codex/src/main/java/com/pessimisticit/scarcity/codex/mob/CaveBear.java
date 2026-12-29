package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.BloodColor;
import com.pessimisticit.scarcity.world.model.Body;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.mob.SpeciesProfile;
import java.util.List;
import java.util.Map;

/** The cave bear: a {@link Bear} of the {@link Beast}. */
public final class CaveBear extends Bear implements Beast {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "cave-bear";

    private static final Map<String, String> COLOURS = colours(
            "body", "#8a8478",
            "accent", "#e0d8c0",
            "detail", "#524e46",
            "outline", "#181612");

    /** For Jackson and {@link SpeciesList}. */
    CaveBear() {
        super(PROTOTYPE, "cave bear");
    }

    @Override
    protected SpeciesProfile profile() {
        return SpeciesProfile.builder()
                .mass(500_000.0)
                .speed(1.4)
                .vision(10.0)
                .radius(0.65)
                .hp(35.0)
                .level(17.0)
                .challenge(0.27)
                .strength(11.0)
                .dexterity(5.0)
                .intelligence(2.0)
                .body(new Body(true))
                .bloodColor(BloodColor.RED)
                .naturalDamage(6.0, new DamageTypes(0.8, 0.1, 0.1))
                .naturalReach(0.4)
                .naturalStrikeTime(1.2)
                .naturalProtection(new Protection(4.5, 3.5, 3.5))
                .skill("unarmed", 8.0)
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

    /** It is hard to scare. */
    @Override
    public double fleesBelow() {
        return 0.2;
    }

    @Override
    protected List<String> voices() {
        return List.of("roar");
    }
}
