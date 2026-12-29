package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.BloodColor;
import com.pessimisticit.scarcity.world.model.Body;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.mob.SpeciesProfile;
import java.util.List;
import java.util.Map;

/** The goblin: a {@link Humanoid} of the {@link Goblinkin}. */
public final class Goblin extends Humanoid implements Goblinkin {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "goblin";

    private static final Map<String, String> COLOURS = colours(
            "skin", "#7f9a4a",
            "hair", "#2e2a1a",
            "eyes", "#d9b13a",
            "primary", "#5f4b32",
            "secondary", "#b0532e",
            "limbs", "#4c3c28",
            "outline", "#1e1a10");

    /** For Jackson and {@link SpeciesList}. */
    Goblin() {
        super(PROTOTYPE, "goblin");
    }

    @Override
    protected SpeciesProfile profile() {
        return SpeciesProfile.builder()
                .mass(40_000.0)
                .speed(0.8)
                .vision(10.0)
                .radius(0.25)
                .hp(8.0)
                .level(2.4)
                .challenge(0.16)
                .strength(2.2)
                .dexterity(5.0)
                .intelligence(3.0)
                .body(new Body(true))
                .bloodColor(BloodColor.RED)
                .naturalDamage(1.5, DamageTypes.BLUDGEONING)
                .naturalReach(0.25)
                .naturalStrikeTime(1.0)
                .skill("unarmed", 2.0)
                .skill("daggers", 1.0)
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
        return List.of("shriek");
    }
}
