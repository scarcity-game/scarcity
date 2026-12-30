package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.BloodColor;
import com.pessimisticit.scarcity.world.model.Body;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.mob.SpeciesProfile;
import java.util.List;
import java.util.Map;

/** The great stag: an {@link Ungulate} of the {@link Beast}s. */
public final class GreatStag extends Ungulate implements Beast {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "great-stag";

    private static final Map<String, String> COLOURS = colours(
            "body", "#6a4a30",
            "accent", "#e8dcc0",
            "detail", "#4a3220",
            "outline", "#0c0806");

    /** For Jackson and {@link SpeciesList}. */
    GreatStag() {
        super(PROTOTYPE, "great stag");
    }

    @Override
    protected SpeciesProfile profile() {
        return SpeciesProfile.builder()
                .mass(500_000.0)
                .speed(2.0)
                .vision(8.0)
                .radius(0.55)
                .hp(44.5)
                .level(19.0)
                .challenge(0.34)
                .strength(13.1)
                .dexterity(5.1)
                .intelligence(1.0)
                .body(new Body(true))
                .bloodColor(BloodColor.RED)
                .naturalDamage(6.1, new DamageTypes(0.0, 0.5, 0.5))
                .naturalReach(0.4)
                .naturalStrikeTime(1.2)
                .naturalProtection(new Protection(4.9, 4.1, 5.7))
                .skill("unarmed", 8.8)
                .skill("dodging", 1.8)
                .build();
    }

    @Override
    protected String intelligence() {
        return GRAZER;
    }

    @Override
    public double confrontedWithin() {
        return 5.0;
    }

    @Override
    public boolean timid() {
        return true;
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
