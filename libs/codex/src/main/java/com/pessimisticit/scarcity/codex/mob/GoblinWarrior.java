package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.BloodColor;
import com.pessimisticit.scarcity.world.model.Body;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.mob.SpeciesProfile;
import java.util.List;
import java.util.Map;

/** The goblin warrior: a {@link Humanoid} of the {@link Goblinkin}. */
public final class GoblinWarrior extends Humanoid implements Goblinkin {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "goblin-warrior";

    private static final Map<String, String> COLOURS = colours(
            "skin", "#6f8f3e",
            "hair", "#2a2616",
            "eyes", "#d9a53a",
            "primary", "#4a4a52",
            "secondary", "#8c3f2a",
            "limbs", "#46382a",
            "outline", "#1c180e");

    /** For Jackson and {@link SpeciesList}. */
    GoblinWarrior() {
        super(PROTOTYPE, "goblin warrior");
    }

    @Override
    protected SpeciesProfile profile() {
        return SpeciesProfile.builder()
                .mass(50_000.0)
                .speed(0.85)
                .vision(10.0)
                .radius(0.27)
                .hp(14.0)
                .level(4.8)
                .challenge(0.32)
                .strength(3.5)
                .dexterity(5.0)
                .intelligence(3.0)
                .body(new Body(true))
                .bloodColor(BloodColor.RED)
                .naturalDamage(1.8, DamageTypes.BLUDGEONING)
                .naturalReach(0.25)
                .naturalStrikeTime(1.0)
                .skill("unarmed", 3.0)
                .skill("swords", 3.0)
                .skill("spears", 2.0)
                .skill("shields", 2.0)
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
        return List.of("shriek");
    }
}
