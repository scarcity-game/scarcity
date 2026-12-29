package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.mob.SpeciesProfile;
import java.util.Map;

/** The wraith: a {@link Spectre} of the {@link Undead}. */
public final class Wraith extends Spectre implements Undead {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "wraith";

    private static final Map<String, String> COLOURS = colours(
            "body", "#6a6a88",
            "accent", "#b86af0",
            "detail", "#34344a",
            "outline", "#0a0a14");

    /** For Jackson and {@link SpeciesList}. */
    Wraith() {
        super(PROTOTYPE, "wraith");
    }

    @Override
    protected SpeciesProfile profile() {
        return SpeciesProfile.builder()
                .mass(100.0)
                .speed(1.1)
                .vision(14.0)
                .radius(0.27)
                .hp(24.0)
                .level(11.0)
                .challenge(0.69)
                .strength(3.0)
                .dexterity(8.0)
                .intelligence(8.0)
                .naturalDamage(4.2, DamageTypes.SLASHING)
                .naturalReach(0.35)
                .naturalStrikeTime(1.0)
                .naturalProtection(new Protection(5.0, 6.0, 4.0))
                .skill("unarmed", 6.0)
                .skill("daggers", 3.0)
                .skill("dodging", 6.0)
                .build();
    }

    @Override
    protected String intelligence() {
        return BRAWLER;
    }

    @Override
    protected Map<String, String> colours() {
        return COLOURS;
    }
}
