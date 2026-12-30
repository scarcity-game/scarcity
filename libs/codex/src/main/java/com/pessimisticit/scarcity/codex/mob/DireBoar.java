package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.BloodColor;
import com.pessimisticit.scarcity.world.model.Body;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.mob.SpeciesProfile;
import java.util.Map;

/** The dire boar: an {@link Ungulate} of the {@link Beast}. */
public final class DireBoar extends Ungulate implements Beast {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "dire-boar";

    private static final Map<String, String> COLOURS = colours(
            "body", "#5a3a2a",
            "accent", "#d8c8a8",
            "detail", "#3a2418",
            "outline", "#120a06");

    /** For Jackson and {@link SpeciesList}. */
    DireBoar() {
        super(PROTOTYPE, "dire boar");
    }

    @Override
    protected SpeciesProfile profile() {
        return SpeciesProfile.builder()
                .mass(200_000.0)
                .speed(1.5)
                .vision(8.0)
                .radius(0.45)
                .hp(18.0)
                .level(7.5)
                .challenge(0.46)
                .strength(7.0)
                .dexterity(4.0)
                .intelligence(1.0)
                .body(new Body(true))
                .bloodColor(BloodColor.RED)
                .naturalDamage(3.8, new DamageTypes(0.3, 0.7, 0.0))
                .naturalReach(0.35)
                .naturalStrikeTime(1.1)
                .naturalProtection(new Protection(4.0, 3.0, 3.0))
                .skill("unarmed", 5.0)
                .skill("dodging", 1.0)
                .build();
    }

    @Override
    protected String intelligence() {
        return GRAZER;
    }

    @Override
    public double confrontedWithin() {
        return 3.0;
    }

    @Override
    protected Map<String, String> colours() {
        return COLOURS;
    }
}
