package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.BloodColor;
import com.pessimisticit.scarcity.world.model.Body;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.mob.SpeciesProfile;
import java.util.List;
import java.util.Map;

/** The lesser demon: a {@link Demon} of the {@link Demonic}. */
public final class LesserDemon extends Demon implements Demonic {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "lesser-demon";

    private static final Map<String, String> COLOURS = colours(
            "body", "#8a2a3a",
            "accent", "#f09a38",
            "detail", "#5a1a4a",
            "outline", "#1c060a");

    /** For Jackson and {@link SpeciesList}. */
    LesserDemon() {
        super(PROTOTYPE, "lesser demon");
    }

    @Override
    protected SpeciesProfile profile() {
        return SpeciesProfile.builder()
                .mass(120_000.0)
                .speed(1.3)
                .vision(12.0)
                .radius(0.35)
                .hp(26.0)
                .level(11.0)
                .challenge(0.59)
                .strength(6.5)
                .dexterity(7.0)
                .intelligence(6.0)
                .body(new Body(true))
                .bloodColor(BloodColor.BLACK)
                .naturalDamage(4.2, DamageTypes.SLASHING)
                .naturalReach(0.4)
                .naturalStrikeTime(1.0)
                .naturalProtection(new Protection(3.0, 3.0, 3.0))
                .skill("unarmed", 7.0)
                .skill("flails", 4.0)
                .skill("dodging", 4.0)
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

    @Override
    protected List<String> voices() {
        return List.of("shriek");
    }
}
