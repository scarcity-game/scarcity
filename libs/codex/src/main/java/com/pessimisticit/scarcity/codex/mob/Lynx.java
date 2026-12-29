package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.BloodColor;
import com.pessimisticit.scarcity.world.model.Body;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.mob.SpeciesProfile;
import java.util.List;
import java.util.Map;

/** The lynx: a {@link Feline} of the {@link Beast}. */
public final class Lynx extends Feline implements Beast {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "lynx";

    private static final Map<String, String> COLOURS = colours(
            "body", "#a89a7a",
            "accent", "#e8e0c8",
            "detail", "#645a44",
            "outline", "#1a160e");

    /** For Jackson and {@link SpeciesList}. */
    Lynx() {
        super(PROTOTYPE, "lynx");
    }

    @Override
    protected SpeciesProfile profile() {
        return SpeciesProfile.builder()
                .mass(18_000.0)
                .speed(2.0)
                .vision(12.0)
                .radius(0.25)
                .hp(9.0)
                .level(3.9)
                .challenge(0.55)
                .strength(2.8)
                .dexterity(9.0)
                .intelligence(2.0)
                .body(new Body(true))
                .bloodColor(BloodColor.RED)
                .naturalDamage(2.4, new DamageTypes(0.7, 0.3, 0.0))
                .naturalReach(0.25)
                .naturalStrikeTime(0.8)
                .naturalProtection(new Protection(0.6, 0.4, 0.4))
                .skill("unarmed", 4.0)
                .skill("dodging", 5.0)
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
        return List.of("yowl");
    }
}
