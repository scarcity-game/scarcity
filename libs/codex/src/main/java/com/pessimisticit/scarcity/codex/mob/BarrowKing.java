package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.BloodColor;
import com.pessimisticit.scarcity.world.model.Body;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.mob.SpeciesProfile;
import java.util.Map;

/** The barrow king: a {@link Humanoid} of the {@link Undead}. */
public final class BarrowKing extends Humanoid implements Undead {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "barrow-king";

    private static final Map<String, String> COLOURS = colours(
            "skin", "#787f86",
            "hair", "#c8ccd0",
            "eyes", "#7ad0c0",
            "primary", "#4a3a1a",
            "secondary", "#c8a848",
            "limbs", "#16161c",
            "outline", "#050508");

    /** For Jackson and {@link SpeciesList}. */
    BarrowKing() {
        super(PROTOTYPE, "barrow king");
    }

    @Override
    protected SpeciesProfile profile() {
        return SpeciesProfile.builder()
                .mass(95_000.0)
                .speed(1.0)
                .vision(16.0)
                .radius(0.28)
                .hp(128.0)
                .level(55.0)
                .challenge(0.28)
                .strength(24.0)
                .dexterity(14.0)
                .intelligence(14.0)
                .body(new Body(true))
                .bloodColor(BloodColor.BLACK)
                .naturalDamage(8.0, DamageTypes.BLUDGEONING)
                .naturalReach(0.25)
                .naturalStrikeTime(1.0)
                .naturalProtection(new Protection(10.0, 16.0, 8.0))
                .skill("unarmed", 17.0)
                .skill("swords", 34.0)
                .skill("shields", 24.0)
                .skill("armour", 26.0)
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
