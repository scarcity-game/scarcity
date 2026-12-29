package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.BloodColor;
import com.pessimisticit.scarcity.world.model.Body;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.mob.SpeciesProfile;
import java.util.Map;

/** The panther: a {@link Feline} of the {@link Beast}. */
public final class Panther extends Feline implements Beast {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "panther";

    private static final Map<String, String> COLOURS = colours(
            "body", "#3a3a4a",
            "accent", "#8a9ac8",
            "detail", "#22222c",
            "outline", "#08080c");

    /** For Jackson and {@link SpeciesList}. */
    Panther() {
        super(PROTOTYPE, "panther");
    }

    @Override
    protected SpeciesProfile profile() {
        return SpeciesProfile.builder()
                .mass(60_000.0)
                .speed(2.2)
                .vision(12.0)
                .radius(0.3)
                .hp(18.0)
                .level(8.4)
                .challenge(0.58)
                .strength(4.5)
                .dexterity(10.0)
                .intelligence(2.0)
                .body(new Body(true))
                .bloodColor(BloodColor.RED)
                .naturalDamage(3.4, new DamageTypes(0.7, 0.3, 0.0))
                .naturalReach(0.3)
                .naturalStrikeTime(0.8)
                .naturalProtection(new Protection(1.0, 0.7, 0.7))
                .skill("unarmed", 5.0)
                .skill("dodging", 6.0)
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
