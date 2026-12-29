package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.BloodColor;
import com.pessimisticit.scarcity.world.model.Body;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.mob.SpeciesProfile;
import java.util.Map;

/** The bone dragon, what is left of one: a {@link Dragon} of the {@link Undead}. */
public final class BoneDragon extends Dragon implements Undead {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "bone-dragon";

    private static final Map<String, String> COLOURS = colours(
            "body", "#d8d0b8",
            "accent", "#7ad0c0",
            "detail", "#8a8268",
            "outline", "#1a1812");

    /** For Jackson and {@link SpeciesList}. */
    BoneDragon() {
        super(PROTOTYPE, "bone dragon");
    }

    @Override
    protected SpeciesProfile profile() {
        return SpeciesProfile.builder()
                .mass(1_600_000.0)
                .speed(1.3)
                .vision(18.0)
                .radius(1.3)
                .hp(175.0)
                .level(60.0)
                .challenge(0.61)
                .strength(29.0)
                .dexterity(12.0)
                .intelligence(16.0)
                .body(new Body(true))
                .bloodColor(BloodColor.BLACK)
                .naturalDamage(25.0, new DamageTypes(0.5, 0.4, 0.1))
                .naturalReach(0.85)
                .naturalStrikeTime(1.3)
                .naturalProtection(new Protection(24.0, 28.0, 12.0))
                .skill("unarmed", 28.0)
                .skill("dodging", 10.0)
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
}
