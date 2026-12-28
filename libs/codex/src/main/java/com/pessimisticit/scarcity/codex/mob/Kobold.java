package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.BloodColor;
import com.pessimisticit.scarcity.world.model.Body;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.mob.SpeciesProfile;
import java.util.Map;

/** The kobold: a {@link Smallfolk} of the {@link Goblinkin}. */
public final class Kobold extends Smallfolk implements Goblinkin {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "kobold";

    private static final Map<String, String> COLOURS = colours(
            "body", "#a0603a",
            "accent", "#d8c060",
            "detail", "#7a8a50",
            "outline", "#1e1410");

    /** For Jackson and {@link SpeciesList}. */
    Kobold() {
        super(PROTOTYPE, "kobold");
    }

    @Override
    protected SpeciesProfile profile() {
        return SpeciesProfile.builder()
                .mass(25_000.0)
                .speed(0.8)
                .vision(10.0)
                .radius(0.2)
                .hp(5.0)
                .level(1.2)
                .challenge(0.39)
                .strength(1.6)
                .dexterity(5.0)
                .intelligence(2.0)
                .body(new Body(true))
                .bloodColor(BloodColor.RED)
                .naturalDamage(1.2, DamageTypes.BLUDGEONING)
                .naturalReach(0.25)
                .naturalStrikeTime(1.0)
                .naturalProtection(new Protection(1.0, 0.7, 0.5))
                .skill("unarmed", 2.0)
                .skill("daggers", 1.0)
                .skill("dodging", 1.0)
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
