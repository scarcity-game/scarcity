package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.BloodColor;
import com.pessimisticit.scarcity.world.model.Body;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.mob.SpeciesProfile;
import java.util.List;
import java.util.Map;

/** The goblin chief: a {@link Humanoid} of the {@link Goblinkin}. */
public final class GoblinChief extends Humanoid implements Goblinkin {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "goblin-chief";

    private static final Map<String, String> COLOURS = colours(
            "skin", "#5f8a34",
            "hair", "#1a1a10",
            "eyes", "#e8c040",
            "primary", "#5a2a22",
            "secondary", "#d8a030",
            "limbs", "#3a2e22",
            "outline", "#16120a");

    /** For Jackson and {@link SpeciesList}. */
    GoblinChief() {
        super(PROTOTYPE, "goblin chief");
    }

    @Override
    protected SpeciesProfile profile() {
        return SpeciesProfile.builder()
                .mass(60_000.0)
                .speed(0.85)
                .vision(12.0)
                .radius(0.28)
                .hp(24.0)
                .level(9.4)
                .challenge(0.29)
                .strength(5.0)
                .dexterity(6.0)
                .intelligence(4.0)
                .body(new Body(true))
                .bloodColor(BloodColor.RED)
                .naturalDamage(2.2, DamageTypes.BLUDGEONING)
                .naturalReach(0.25)
                .naturalStrikeTime(1.0)
                .naturalProtection(new Protection(0.5, 0.3, 0.5))
                .skill("unarmed", 4.0)
                .skill("axes", 5.0)
                .skill("swords", 3.0)
                .skill("shields", 4.0)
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
        return List.of("shriek");
    }
}
