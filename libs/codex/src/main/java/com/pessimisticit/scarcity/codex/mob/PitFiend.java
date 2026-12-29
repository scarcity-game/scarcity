package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.BloodColor;
import com.pessimisticit.scarcity.world.model.Body;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.mob.SpeciesProfile;
import java.util.Map;

/** The pit fiend: a {@link Demon} of the {@link Demonic}. */
public final class PitFiend extends Demon implements Demonic {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "pit-fiend";

    private static final Map<String, String> COLOURS = colours(
            "body", "#8a1e1e",
            "accent", "#f8c040",
            "detail", "#4a0e14",
            "outline", "#140204");

    /** For Jackson and {@link SpeciesList}. */
    PitFiend() {
        super(PROTOTYPE, "pit fiend");
    }

    @Override
    protected SpeciesProfile profile() {
        return SpeciesProfile.builder()
                .mass(350_000.0)
                .speed(1.5)
                .vision(16.0)
                .radius(0.75)
                .hp(84.0)
                .level(41.0)
                .challenge(0.19)
                .strength(17.0)
                .dexterity(13.0)
                .intelligence(13.0)
                .body(new Body(true))
                .bloodColor(BloodColor.BLACK)
                .naturalDamage(12.0, new DamageTypes(0.6, 0.2, 0.2))
                .naturalReach(0.55)
                .naturalStrikeTime(1.0)
                .naturalProtection(new Protection(12.0, 12.0, 10.0))
                .skill("unarmed", 17.0)
                .skill("swords", 18.0)
                .skill("dodging", 10.0)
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
