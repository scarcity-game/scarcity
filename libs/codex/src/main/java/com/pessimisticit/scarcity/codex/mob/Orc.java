package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.BloodColor;
import com.pessimisticit.scarcity.world.model.Body;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.mob.SpeciesProfile;
import java.util.List;
import java.util.Map;

/** The orc: a {@link Humanoid} of the {@link Goblinkin}. */
public final class Orc extends Humanoid implements Goblinkin {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "orc";

    private static final Map<String, String> COLOURS = colours(
            "skin", "#5a6a4a",
            "hair", "#14140e",
            "eyes", "#d84a3a",
            "primary", "#5a4a3a",
            "secondary", "#6a2a22",
            "limbs", "#3e3428",
            "outline", "#14100a");

    /** For Jackson and {@link SpeciesList}. */
    Orc() {
        super(PROTOTYPE, "orc");
    }

    @Override
    protected SpeciesProfile profile() {
        return SpeciesProfile.builder()
                .mass(85_000.0)
                .speed(0.85)
                .vision(10.0)
                .radius(0.3)
                .hp(14.0)
                .level(5.7)
                .challenge(0.16)
                .strength(4.0)
                .dexterity(4.0)
                .intelligence(2.0)
                .body(new Body(true))
                .bloodColor(BloodColor.RED)
                .naturalDamage(2.2, DamageTypes.BLUDGEONING)
                .naturalReach(0.25)
                .naturalStrikeTime(1.0)
                .naturalProtection(new Protection(0.5, 0.3, 0.5))
                .skill("unarmed", 3.0)
                .skill("axes", 3.0)
                .skill("clubs", 2.0)
                .skill("shields", 2.0)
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

    @Override
    protected List<String> voices() {
        return List.of("roar");
    }
}
