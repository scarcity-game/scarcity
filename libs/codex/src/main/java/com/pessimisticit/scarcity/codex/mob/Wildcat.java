package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.BloodColor;
import com.pessimisticit.scarcity.world.model.Body;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.mob.SpeciesProfile;
import java.util.List;
import java.util.Map;

/** The wildcat: a {@link Feline} of the {@link Beast}. */
public final class Wildcat extends Feline implements Beast {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "wildcat";

    private static final Map<String, String> COLOURS = colours(
            "body", "#a08258",
            "accent", "#c8b060",
            "detail", "#5a4228",
            "outline", "#1f170d");

    /** For Jackson and {@link SpeciesList}. */
    Wildcat() {
        super(PROTOTYPE, "wildcat");
    }

    @Override
    protected SpeciesProfile profile() {
        return SpeciesProfile.builder()
                .mass(5_000.0)
                .speed(1.8)
                .vision(10.0)
                .radius(0.2)
                .hp(5.0)
                .level(1.8)
                .challenge(0.66)
                .strength(2.5)
                .dexterity(9.0)
                .intelligence(2.0)
                .body(new Body(true))
                .bloodColor(BloodColor.RED)
                .naturalDamage(1.8, new DamageTypes(0.8, 0.2, 0.0))
                .naturalReach(0.2)
                .naturalStrikeTime(0.8)
                .naturalProtection(new Protection(0.5, 0.3, 0.3))
                .skill("unarmed", 3.0)
                .skill("dodging", 4.0)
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
        return List.of("yowl");
    }
}
