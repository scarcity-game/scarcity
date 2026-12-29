package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.BloodColor;
import com.pessimisticit.scarcity.world.model.Body;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.mob.SpeciesProfile;
import java.util.List;
import java.util.Map;

/** The primal bear: a {@link Bear} of the {@link Beast}. */
public final class PrimalBear extends Bear implements Beast {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "primal-bear";

    private static final Map<String, String> COLOURS = colours(
            "body", "#4a3a30",
            "accent", "#b89a78",
            "detail", "#2a201a",
            "outline", "#0c0806");

    /** For Jackson and {@link SpeciesList}. */
    PrimalBear() {
        super(PROTOTYPE, "primal bear");
    }

    @Override
    protected SpeciesProfile profile() {
        return SpeciesProfile.builder()
                .mass(1_100_000.0)
                .speed(1.5)
                .vision(12.0)
                .radius(0.95)
                .hp(115.0)
                .level(40.0)
                .challenge(0.49)
                .strength(22.0)
                .dexterity(8.0)
                .intelligence(3.0)
                .body(new Body(true))
                .bloodColor(BloodColor.RED)
                .naturalDamage(14.5, new DamageTypes(0.6, 0.1, 0.3))
                .naturalReach(0.65)
                .naturalStrikeTime(1.1)
                .naturalProtection(new Protection(10.0, 8.0, 9.0))
                .skill("unarmed", 18.0)
                .skill("dodging", 5.0)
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

    @Override
    protected List<String> voices() {
        return List.of("roar");
    }
}
