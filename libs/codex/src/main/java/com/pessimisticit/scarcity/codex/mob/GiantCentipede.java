package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.BloodColor;
import com.pessimisticit.scarcity.world.model.Body;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.mob.SpeciesProfile;
import java.util.Map;

/** The giant centipede: an {@link Centipede} of the {@link Swarm}. */
public final class GiantCentipede extends Centipede implements Swarm {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "giant-centipede";

    private static final Map<String, String> COLOURS = colours(
            "body", "#8a4a2a",
            "accent", "#d8a030",
            "detail", "#5a3a22",
            "outline", "#1a0f08");

    /** For Jackson and {@link SpeciesList}. */
    GiantCentipede() {
        super(PROTOTYPE, "giant centipede");
    }

    @Override
    protected SpeciesProfile profile() {
        return SpeciesProfile.builder()
                .mass(1_500.0)
                .speed(1.5)
                .vision(8.0)
                .radius(0.15)
                .hp(6.0)
                .level(3.1)
                .challenge(0.42)
                .strength(1.6)
                .dexterity(7.0)
                .intelligence(1.0)
                .body(new Body(false))
                .bloodColor(BloodColor.YELLOW)
                .naturalDamage(1.6, new DamageTypes(0.2, 0.8, 0.0))
                .naturalReach(0.15)
                .naturalStrikeTime(0.8)
                .naturalProtection(new Protection(1.5, 1.0, 0.6))
                .skill("unarmed", 2.5)
                .skill("dodging", 3.0)
                .build();
    }

    @Override
    protected String intelligence() {
        return MICROBE;
    }

    @Override
    protected Map<String, String> colours() {
        return COLOURS;
    }
}
