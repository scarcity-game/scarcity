package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.BloodColor;
import com.pessimisticit.scarcity.world.model.Body;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.mob.SpeciesProfile;
import java.util.Map;

/** The brown bear: a {@link Bear} of the {@link Beast}. */
public final class BrownBear extends Bear implements Beast {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "brown-bear";

    private static final Map<String, String> COLOURS = colours(
            "body", "#6a4a2e",
            "accent", "#c8a070",
            "detail", "#3e2a18",
            "outline", "#140c06");

    /** For Jackson and {@link SpeciesList}. */
    BrownBear() {
        super(PROTOTYPE, "brown bear");
    }

    @Override
    protected SpeciesProfile profile() {
        return SpeciesProfile.builder()
                .mass(300_000.0)
                .speed(1.5)
                .vision(10.0)
                .radius(0.5)
                .hp(24.0)
                .level(10.0)
                .challenge(0.4)
                .strength(8.0)
                .dexterity(5.0)
                .intelligence(2.0)
                .body(new Body(true))
                .bloodColor(BloodColor.RED)
                .naturalDamage(4.2, new DamageTypes(0.8, 0.1, 0.1))
                .naturalReach(0.35)
                .naturalStrikeTime(1.1)
                .naturalProtection(new Protection(3.0, 2.5, 2.5))
                .skill("unarmed", 6.0)
                .skill("dodging", 2.0)
                .build();
    }

    @Override
    protected String intelligence() {
        return GRAZER;
    }

    @Override
    public double confrontedWithin() {
        return 4.0;
    }

    @Override
    protected Map<String, String> colours() {
        return COLOURS;
    }
}
