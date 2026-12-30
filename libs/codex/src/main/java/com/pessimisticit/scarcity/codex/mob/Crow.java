package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.BloodColor;
import com.pessimisticit.scarcity.world.model.Body;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.mob.SpeciesProfile;
import java.util.List;
import java.util.Map;

/** The crow: a {@link Bird} of the {@link Winged}. */
public final class Crow extends Bird implements Winged {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "crow";

    private static final Map<String, String> COLOURS = colours(
            "body", "#5a5a66",
            "accent", "#c9a040",
            "detail", "#2c2c34",
            "outline", "#0e0e12");

    /** For Jackson and {@link SpeciesList}. */
    Crow() {
        super(PROTOTYPE, "crow");
    }

    @Override
    protected SpeciesProfile profile() {
        return SpeciesProfile.builder()
                .mass(500.0)
                .speed(2.2)
                .vision(12.0)
                .radius(0.1)
                .hp(2.0)
                .level(1.0)
                .challenge(0.12)
                .strength(0.8)
                .dexterity(9.0)
                .intelligence(2.0)
                .body(new Body(true))
                .bloodColor(BloodColor.RED)
                .naturalDamage(0.65, DamageTypes.PIERCING)
                .naturalReach(0.15)
                .naturalStrikeTime(0.8)
                .skill("unarmed", 1.0)
                .skill("dodging", 3.0)
                .build();
    }

    @Override
    protected String intelligence() {
        return GRAZER;
    }

    @Override
    public double confrontedWithin() {
        return 4.0;
    }

    @Override
    public boolean timid() {
        return true;
    }

    @Override
    protected Map<String, String> colours() {
        return COLOURS;
    }

    @Override
    protected List<String> voices() {
        return List.of("caw");
    }
}
