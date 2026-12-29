package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.BloodColor;
import com.pessimisticit.scarcity.world.model.Body;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.mob.SpeciesProfile;
import java.util.List;
import java.util.Map;

/** The wight: a {@link Humanoid} of the {@link Undead}. */
public final class Wight extends Humanoid implements Undead {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "wight";

    private static final Map<String, String> COLOURS = colours(
            "skin", "#a8b0b8",
            "hair", "#d0d4d8",
            "eyes", "#58e0d0",
            "primary", "#2e3a4a",
            "secondary", "#8a98a8",
            "limbs", "#2a3240",
            "outline", "#0c1018");

    /** For Jackson and {@link SpeciesList}. */
    Wight() {
        super(PROTOTYPE, "wight");
    }

    @Override
    protected SpeciesProfile profile() {
        return SpeciesProfile.builder()
                .mass(70_000.0)
                .speed(0.9)
                .vision(12.0)
                .radius(0.27)
                .hp(32.0)
                .level(16.0)
                .challenge(0.23)
                .strength(6.0)
                .dexterity(6.0)
                .intelligence(7.0)
                .body(new Body(true))
                .bloodColor(BloodColor.BLACK)
                .naturalDamage(3.5, new DamageTypes(0.5, 0.1, 0.4))
                .naturalReach(0.25)
                .naturalStrikeTime(1.0)
                .naturalProtection(new Protection(3.0, 5.0, 2.0))
                .skill("unarmed", 6.0)
                .skill("swords", 8.0)
                .skill("shields", 5.0)
                .skill("armour", 5.0)
                .skill("dodging", 3.0)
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
        return List.of("moan");
    }
}
