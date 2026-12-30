package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.BloodColor;
import com.pessimisticit.scarcity.world.model.Body;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.mob.SpeciesProfile;
import java.util.List;
import java.util.Map;

/** The wild bull: an {@link Ungulate} of the {@link Beast}. */
public final class WildBull extends Ungulate implements Beast {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "wild-bull";

    private static final Map<String, String> COLOURS = colours(
            "body", "#3a2a22",
            "accent", "#e8d8c0",
            "detail", "#241812",
            "outline", "#0c0806");

    /** For Jackson and {@link SpeciesList}. */
    WildBull() {
        super(PROTOTYPE, "wild bull");
    }

    @Override
    protected SpeciesProfile profile() {
        return SpeciesProfile.builder()
                .mass(450_000.0)
                .speed(1.4)
                .vision(8.0)
                .radius(0.55)
                .hp(22.0)
                .level(9.4)
                .challenge(0.34)
                .strength(8.0)
                .dexterity(4.0)
                .intelligence(1.0)
                .body(new Body(true))
                .bloodColor(BloodColor.RED)
                .naturalDamage(4.0, new DamageTypes(0.0, 0.5, 0.5))
                .naturalReach(0.4)
                .naturalStrikeTime(1.2)
                .naturalProtection(new Protection(3.0, 2.5, 3.5))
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

    @Override
    protected List<String> voices() {
        return List.of("bellow");
    }
}
