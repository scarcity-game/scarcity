package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.BloodColor;
import com.pessimisticit.scarcity.world.model.Body;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.mob.SpeciesProfile;
import java.util.List;
import java.util.Map;

/** The orc chieftain: a {@link Humanoid} of the {@link Goblinkin}. */
public final class OrcChieftain extends Humanoid implements Goblinkin {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "orc-chieftain";

    private static final Map<String, String> COLOURS = colours(
            "skin", "#3e4e34",
            "hair", "#0a0a08",
            "eyes", "#f0583a",
            "primary", "#2e2a26",
            "secondary", "#c8a030",
            "limbs", "#26221c",
            "outline", "#0c0a06");

    /** For Jackson and {@link SpeciesList}. */
    OrcChieftain() {
        super(PROTOTYPE, "orc chieftain");
    }

    @Override
    protected SpeciesProfile profile() {
        return SpeciesProfile.builder()
                .mass(110_000.0)
                .speed(0.9)
                .vision(12.0)
                .radius(0.3)
                .hp(28.0)
                .level(13.0)
                .challenge(0.31)
                .strength(7.0)
                .dexterity(6.0)
                .intelligence(3.0)
                .body(new Body(true))
                .bloodColor(BloodColor.RED)
                .naturalDamage(3.4, DamageTypes.BLUDGEONING)
                .naturalReach(0.3)
                .naturalStrikeTime(1.0)
                .naturalProtection(new Protection(1.0, 0.7, 0.8))
                .skill("unarmed", 5.0)
                .skill("axes", 8.0)
                .skill("swords", 6.0)
                .skill("shields", 5.0)
                .skill("armour", 4.0)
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
        return List.of("roar");
    }
}
