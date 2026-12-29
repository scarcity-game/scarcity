package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.BloodColor;
import com.pessimisticit.scarcity.world.model.Body;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.mob.SpeciesProfile;
import java.util.Map;

/** The demon lord: a {@link Demon} of the {@link Demonic}. */
public final class DemonLord extends Demon implements Demonic {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "demon-lord";

    private static final Map<String, String> COLOURS = colours(
            "body", "#241018",
            "accent", "#ff6a28",
            "detail", "#5a1018",
            "outline", "#060204");

    /** For Jackson and {@link SpeciesList}. */
    DemonLord() {
        super(PROTOTYPE, "demon lord");
    }

    @Override
    protected SpeciesProfile profile() {
        return SpeciesProfile.builder()
                .mass(450_000.0)
                .speed(1.5)
                .vision(18.0)
                .radius(0.85)
                .hp(110.0)
                .level(46.0)
                .challenge(0.31)
                .strength(22.0)
                .dexterity(16.0)
                .intelligence(18.0)
                .body(new Body(true))
                .bloodColor(BloodColor.BLACK)
                .naturalDamage(16.0, new DamageTypes(0.6, 0.2, 0.2))
                .naturalReach(0.65)
                .naturalStrikeTime(1.0)
                .naturalProtection(new Protection(16.0, 16.0, 13.0))
                .skill("unarmed", 22.0)
                .skill("swords", 23.0)
                .skill("dodging", 13.0)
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
