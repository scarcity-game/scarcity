package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.BloodColor;
import com.pessimisticit.scarcity.world.model.Body;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.mob.SpeciesProfile;
import java.util.Map;

/** The wild boar: a {@link Ungulate} of the {@link Beast}. */
public final class WildBoar extends Ungulate implements Beast {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "wild-boar";

    private static final Map<String, String> COLOURS = colours(
            "body", "#7a5a4a",
            "accent", "#e0d6ba",
            "detail", "#3a281c",
            "outline", "#1a120b");

    /** For Jackson and {@link SpeciesList}. */
    WildBoar() {
        super(PROTOTYPE, "wild boar");
    }

    @Override
    protected SpeciesProfile profile() {
        return SpeciesProfile.builder()
                .mass(90_000.0)
                .speed(1.4)
                .vision(8.0)
                .radius(0.4)
                .hp(10.0)
                .level(2.7)
                .challenge(0.37)
                .strength(4.0)
                .dexterity(4.0)
                .intelligence(1.0)
                .body(new Body(true))
                .bloodColor(BloodColor.RED)
                .naturalDamage(2.4, new DamageTypes(0.3, 0.7, 0.0))
                .naturalReach(0.3)
                .naturalStrikeTime(1.0)
                .naturalProtection(new Protection(2.0, 1.5, 1.5))
                .skill("unarmed", 3.0)
                .skill("dodging", 1.0)
                .build();
    }

    @Override
    protected String intelligence() {
        return GRAZER;
    }

    @Override
    public double confrontedWithin() {
        return 2.5;
    }

    @Override
    protected Map<String, String> colours() {
        return COLOURS;
    }
}
