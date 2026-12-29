package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.BloodColor;
import com.pessimisticit.scarcity.world.model.Body;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.mob.SpeciesProfile;
import java.util.List;
import java.util.Map;

/** The orc warrior: a {@link Humanoid} of the {@link Goblinkin}. */
public final class OrcWarrior extends Humanoid implements Goblinkin {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "orc-warrior";

    private static final Map<String, String> COLOURS = colours(
            "skin", "#4e5e40",
            "hair", "#0e0e0a",
            "eyes", "#e8483a",
            "primary", "#4a4036",
            "secondary", "#a03a2a",
            "limbs", "#342c22",
            "outline", "#100c08");

    /** For Jackson and {@link SpeciesList}. */
    OrcWarrior() {
        super(PROTOTYPE, "orc warrior");
    }

    @Override
    protected SpeciesProfile profile() {
        return SpeciesProfile.builder()
                .mass(95_000.0)
                .speed(0.85)
                .vision(10.0)
                .radius(0.3)
                .hp(19.0)
                .level(8.4)
                .challenge(0.34)
                .strength(5.0)
                .dexterity(5.0)
                .intelligence(2.0)
                .body(new Body(true))
                .bloodColor(BloodColor.RED)
                .naturalDamage(2.6, DamageTypes.BLUDGEONING)
                .naturalReach(0.25)
                .naturalStrikeTime(1.0)
                .naturalProtection(new Protection(0.8, 0.5, 0.6))
                .skill("unarmed", 4.0)
                .skill("axes", 5.0)
                .skill("swords", 4.0)
                .skill("shields", 4.0)
                .skill("armour", 2.0)
                .skill("dodging", 2.0)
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
