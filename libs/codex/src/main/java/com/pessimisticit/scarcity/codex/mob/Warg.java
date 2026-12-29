package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.BloodColor;
import com.pessimisticit.scarcity.world.model.Body;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.mob.SpeciesProfile;
import java.util.List;
import java.util.Map;

/** The warg: a {@link Canine} of the {@link Goblinkin}. */
public final class Warg extends Canine implements Goblinkin {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "warg";

    private static final Map<String, String> COLOURS = colours(
            "body", "#6a4a3a",
            "accent", "#c89a5a",
            "detail", "#3e2a20",
            "outline", "#140c08");

    /** For Jackson and {@link SpeciesList}. */
    Warg() {
        super(PROTOTYPE, "warg");
    }

    @Override
    protected SpeciesProfile profile() {
        return SpeciesProfile.builder()
                .mass(60_000.0)
                .speed(2.0)
                .vision(12.0)
                .radius(0.35)
                .hp(15.0)
                .level(6.6)
                .challenge(0.61)
                .strength(4.0)
                .dexterity(7.0)
                .intelligence(3.0)
                .body(new Body(true))
                .bloodColor(BloodColor.RED)
                .naturalDamage(3.0, new DamageTypes(0.1, 0.9, 0.0))
                .naturalReach(0.3)
                .naturalStrikeTime(0.9)
                .naturalProtection(new Protection(1.2, 0.8, 0.8))
                .skill("unarmed", 4.0)
                .skill("dodging", 3.0)
                .build();
    }

    @Override
    protected String intelligence() {
        return PREDATOR;
    }

    @Override
    protected Map<String, String> colours() {
        return COLOURS;
    }

    @Override
    protected List<String> voices() {
        return List.of("snarl");
    }
}
