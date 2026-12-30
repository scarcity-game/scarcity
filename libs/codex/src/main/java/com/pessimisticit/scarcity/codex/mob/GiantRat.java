package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.BloodColor;
import com.pessimisticit.scarcity.world.model.Body;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.mob.SpeciesProfile;
import java.util.Map;

/** The giant rat: a {@link Rodent} of the {@link Swarm}. */
public final class GiantRat extends Rodent implements Swarm {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "giant-rat";

    private static final Map<String, String> COLOURS = colours(
            "body", "#7a6a58",
            "accent", "#b89a8a",
            "detail", "#4a3c30",
            "outline", "#1a140e");

    /** For Jackson and {@link SpeciesList}. */
    GiantRat() {
        super(PROTOTYPE, "giant rat");
    }

    @Override
    protected SpeciesProfile profile() {
        return SpeciesProfile.builder()
                .mass(500.0)
                .speed(1.2)
                .vision(8.0)
                .radius(0.1)
                .hp(3.0)
                .level(0.42)
                .challenge(0.061)
                .strength(0.8)
                .dexterity(6.0)
                .intelligence(1.0)
                .body(new Body(true))
                .bloodColor(BloodColor.RED)
                .naturalDamage(0.6, DamageTypes.PIERCING)
                .naturalReach(0.08)
                .naturalStrikeTime(0.8)
                .skill("unarmed", 1.0)
                .skill("dodging", 2.0)
                .build();
    }

    @Override
    protected String intelligence() {
        return GRAZER;
    }

    @Override
    public double confrontedWithin() {
        return 1.5;
    }

    @Override
    protected Map<String, String> colours() {
        return COLOURS;
    }
}
