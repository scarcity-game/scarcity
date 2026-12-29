package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.BloodColor;
import com.pessimisticit.scarcity.world.model.Body;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.mob.SpeciesProfile;
import java.util.List;
import java.util.Map;

/** The wild dog: a {@link Canine} of the {@link Beast}. */
public final class WildDog extends Canine implements Beast {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "wild-dog";

    private static final Map<String, String> COLOURS = colours(
            "body", "#a07846",
            "accent", "#e8d9a8",
            "detail", "#6e4f2e",
            "outline", "#2a1c10");

    /** For Jackson and {@link SpeciesList}. */
    WildDog() {
        super(PROTOTYPE, "wild dog");
    }

    @Override
    protected SpeciesProfile profile() {
        return SpeciesProfile.builder()
                .mass(18_000.0)
                .speed(1.6)
                .vision(10.0)
                .radius(0.22)
                .hp(6.0)
                .level(2.1)
                .challenge(0.93)
                .strength(3.0)
                .dexterity(8.0)
                .intelligence(1.0)
                .body(new Body(true))
                .bloodColor(BloodColor.RED)
                .naturalDamage(2.0, DamageTypes.PIERCING)
                .naturalReach(0.25)
                .naturalStrikeTime(0.9)
                .naturalProtection(new Protection(0.5, 0.3, 0.3))
                .skill("unarmed", 3.0)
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

    @Override
    protected List<String> voices() {
        return List.of("bark");
    }
}
