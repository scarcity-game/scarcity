package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.BloodColor;
import com.pessimisticit.scarcity.world.model.Body;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.mob.SpeciesProfile;
import java.util.Map;

/** The frost wyrm: a {@link Dragon} of the {@link Reptile}. */
public final class FrostWyrm extends Dragon implements Reptile {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "frost-wyrm";

    private static final Map<String, String> COLOURS = colours(
            "body", "#8aa8b8",
            "accent", "#e8f4f8",
            "detail", "#5a7484",
            "outline", "#141e26");

    /** For Jackson and {@link SpeciesList}. */
    FrostWyrm() {
        super(PROTOTYPE, "frost wyrm");
    }

    @Override
    protected SpeciesProfile profile() {
        return SpeciesProfile.builder()
                .mass(1_800_000.0)
                .speed(1.5)
                .vision(18.0)
                .radius(1.1)
                .hp(122.0)
                .level(47.0)
                .challenge(0.68)
                .strength(21.0)
                .dexterity(11.0)
                .intelligence(12.0)
                .body(new Body(true))
                .bloodColor(BloodColor.RED)
                .naturalDamage(18.5, new DamageTypes(0.4, 0.5, 0.1))
                .naturalReach(0.8)
                .naturalStrikeTime(1.2)
                .naturalProtection(new Protection(18.0, 16.0, 13.0))
                .skill("unarmed", 20.0)
                .skill("dodging", 8.0)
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
