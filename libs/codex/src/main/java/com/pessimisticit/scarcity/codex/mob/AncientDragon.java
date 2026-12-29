package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.BloodColor;
import com.pessimisticit.scarcity.world.model.Body;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.mob.SpeciesProfile;
import java.util.Map;

/** The ancient dragon: a {@link Dragon} of the {@link Reptile}. */
public final class AncientDragon extends Dragon implements Reptile {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "ancient-dragon";

    private static final Map<String, String> COLOURS = colours(
            "body", "#6a2a8a",
            "accent", "#e8c050",
            "detail", "#3e1a54",
            "outline", "#12081a");

    /** For Jackson and {@link SpeciesList}. */
    AncientDragon() {
        super(PROTOTYPE, "ancient dragon");
    }

    @Override
    protected SpeciesProfile profile() {
        return SpeciesProfile.builder()
                .mass(1_500_000.0)
                .speed(1.4)
                .vision(14.0)
                .radius(1.2)
                .hp(60.0)
                .level(30.0)
                .challenge(0.35)
                .strength(13.0)
                .dexterity(8.0)
                .intelligence(10.0)
                .body(new Body(true))
                .bloodColor(BloodColor.RED)
                .naturalDamage(10.0, new DamageTypes(0.5, 0.4, 0.1))
                .naturalReach(0.7)
                .naturalStrikeTime(1.4)
                .naturalProtection(new Protection(12.0, 11.0, 9.0))
                .skill("unarmed", 11.0)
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

    /** It hardly ever flees. */
    @Override
    public double fleesBelow() {
        return 0.1;
    }
}
