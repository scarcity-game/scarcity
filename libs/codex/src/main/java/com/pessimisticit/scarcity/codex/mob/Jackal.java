package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.BloodColor;
import com.pessimisticit.scarcity.world.model.Body;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.mob.SpeciesProfile;
import java.util.List;
import java.util.Map;

/** The jackal: a {@link Canine} of the {@link Beast}. */
public final class Jackal extends Canine implements Beast {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "jackal";

    private static final Map<String, String> COLOURS = colours(
            "body", "#b89a5a",
            "accent", "#e8d8a0",
            "detail", "#6a5430",
            "outline", "#1c1608");

    /** For Jackson and {@link SpeciesList}. */
    Jackal() {
        super(PROTOTYPE, "jackal");
    }

    @Override
    protected SpeciesProfile profile() {
        return SpeciesProfile.builder()
                .mass(10_000.0)
                .speed(1.7)
                .vision(10.0)
                .radius(0.2)
                .hp(5.0)
                .level(1.0)
                .challenge(0.61)
                .strength(1.5)
                .dexterity(6.0)
                .intelligence(1.0)
                .body(new Body(true))
                .bloodColor(BloodColor.RED)
                .naturalDamage(1.5, DamageTypes.PIERCING)
                .naturalReach(0.2)
                .naturalStrikeTime(0.9)
                .naturalProtection(new Protection(0.3, 0.2, 0.2))
                .skill("unarmed", 2.0)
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

    /** It is quick to give up. */
    @Override
    public double fleesBelow() {
        return 0.5;
    }

    @Override
    protected List<String> voices() {
        return List.of("howl", "bark", "gecker");
    }
}
