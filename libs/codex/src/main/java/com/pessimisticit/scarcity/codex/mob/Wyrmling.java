package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.BloodColor;
import com.pessimisticit.scarcity.world.model.Body;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.mob.SpeciesProfile;
import java.util.List;
import java.util.Map;

/** The wyrmling: a {@link Dragon} of the {@link Reptile}. */
public final class Wyrmling extends Dragon implements Reptile {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "wyrmling";

    private static final Map<String, String> COLOURS = colours(
            "body", "#3f7a5a",
            "accent", "#e0c050",
            "detail", "#8a6a3a",
            "outline", "#0f1f16");

    /** For Jackson and {@link SpeciesList}. */
    Wyrmling() {
        super(PROTOTYPE, "wyrmling");
    }

    @Override
    protected SpeciesProfile profile() {
        return SpeciesProfile.builder()
                .mass(15_000.0)
                .speed(1.2)
                .vision(10.0)
                .radius(0.3)
                .hp(9.0)
                .level(3.1)
                .challenge(0.45)
                .strength(4.0)
                .dexterity(6.0)
                .intelligence(3.0)
                .body(new Body(true))
                .bloodColor(BloodColor.RED)
                .naturalDamage(2.4, new DamageTypes(0.4, 0.6, 0.0))
                .naturalReach(0.35)
                .naturalStrikeTime(1.0)
                .naturalProtection(new Protection(4.0, 3.0, 2.0))
                .skill("unarmed", 4.0)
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

    @Override
    protected List<String> voices() {
        return List.of("screech");
    }
}
