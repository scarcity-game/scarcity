package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.BloodColor;
import com.pessimisticit.scarcity.world.model.Body;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.mob.SpeciesProfile;
import java.util.Map;

/** The greater demon: a {@link Demon} of the {@link Demonic}. */
public final class GreaterDemon extends Demon implements Demonic {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "greater-demon";

    private static final Map<String, String> COLOURS = colours(
            "body", "#4a1a2a",
            "accent", "#f05a3a",
            "detail", "#2e0e3a",
            "outline", "#0e0408");

    /** For Jackson and {@link SpeciesList}. */
    GreaterDemon() {
        super(PROTOTYPE, "greater demon");
    }

    @Override
    protected SpeciesProfile profile() {
        return SpeciesProfile.builder()
                .mass(300_000.0)
                .speed(1.4)
                .vision(14.0)
                .radius(0.7)
                .hp(48.0)
                .level(24.0)
                .challenge(0.37)
                .strength(11.0)
                .dexterity(9.0)
                .intelligence(10.0)
                .body(new Body(true))
                .bloodColor(BloodColor.BLACK)
                .naturalDamage(7.0, new DamageTypes(0.6, 0.2, 0.2))
                .naturalReach(0.5)
                .naturalStrikeTime(1.0)
                .naturalProtection(new Protection(7.0, 7.0, 5.0))
                .skill("unarmed", 10.0)
                .skill("swords", 10.0)
                .skill("dodging", 5.0)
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
