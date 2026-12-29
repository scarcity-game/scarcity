package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.BloodColor;
import com.pessimisticit.scarcity.world.model.Body;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.mob.SpeciesProfile;
import java.util.Map;

/** The death knight: a {@link Humanoid} of the {@link Undead}. */
public final class DeathKnight extends Humanoid implements Undead {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "death-knight";

    private static final Map<String, String> COLOURS = colours(
            "skin", "#787f86",
            "hair", "#c8ccd0",
            "eyes", "#e04848",
            "primary", "#1a1a22",
            "secondary", "#8a7a50",
            "limbs", "#16161c",
            "outline", "#050508");

    /** For Jackson and {@link SpeciesList}. */
    DeathKnight() {
        super(PROTOTYPE, "death knight");
    }

    @Override
    protected SpeciesProfile profile() {
        return SpeciesProfile.builder()
                .mass(95_000.0)
                .speed(1.0)
                .vision(16.0)
                .radius(0.28)
                .hp(104.0)
                .level(47.0)
                .challenge(0.28)
                .strength(20.0)
                .dexterity(12.0)
                .intelligence(14.0)
                .body(new Body(true))
                .bloodColor(BloodColor.BLACK)
                .naturalDamage(7.0, DamageTypes.BLUDGEONING)
                .naturalReach(0.25)
                .naturalStrikeTime(1.0)
                .naturalProtection(new Protection(8.0, 13.0, 6.0))
                .skill("unarmed", 14.0)
                .skill("swords", 29.0)
                .skill("shields", 20.0)
                .skill("armour", 22.0)
                .skill("dodging", 8.0)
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
