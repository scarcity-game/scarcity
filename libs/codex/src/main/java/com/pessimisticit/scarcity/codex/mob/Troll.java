package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.BloodColor;
import com.pessimisticit.scarcity.world.model.Body;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Progression;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.mob.SpeciesProfile;
import java.util.List;
import java.util.Map;

/** The troll: a {@link Giant} of the {@link Giantkin}. It heals fast, and half of that even while it is being hit. */
public final class Troll extends Giant implements Giantkin {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "troll";

    private static final Map<String, String> COLOURS = colours(
            "body", "#5a7a5a",
            "accent", "#c8d8a0",
            "detail", "#3a5a3e",
            "outline", "#0e1a10");

    /** For Jackson and {@link SpeciesList}. */
    Troll() {
        super(PROTOTYPE, "troll");
    }

    @Override
    protected SpeciesProfile profile() {
        return SpeciesProfile.builder()
                .mass(350_000.0)
                .speed(1.0)
                .vision(12.0)
                .radius(0.5)
                .hp(36.0)
                .level(13.0)
                .challenge(0.49)
                .strength(9.0)
                .dexterity(5.0)
                .intelligence(2.0)
                .body(new Body(true))
                .bloodColor(BloodColor.GREEN)
                .naturalDamage(5.0, new DamageTypes(0.6, 0.1, 0.3))
                .naturalReach(0.5)
                .naturalStrikeTime(1.1)
                .naturalProtection(new Protection(3.5, 3.0, 3.0))
                .regeneration(5 * Progression.REGENERATION)
                .regenerationWhenStruck(0.5)
                .skill("unarmed", 8.0)
                .skill("clubs", 4.0)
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
