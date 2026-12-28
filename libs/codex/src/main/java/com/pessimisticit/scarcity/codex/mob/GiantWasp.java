package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.BloodColor;
import com.pessimisticit.scarcity.world.model.Body;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.mob.SpeciesProfile;
import java.util.Map;

/** The giant wasp: a {@link Insect} of the {@link Swarm}. */
public final class GiantWasp extends Insect implements Swarm {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "giant-wasp";

    private static final Map<String, String> COLOURS = colours(
            "body", "#c9a02a",
            "accent", "#2a2016",
            "detail", "#e6e0c8",
            "outline", "#1d1810");

    /** For Jackson and {@link SpeciesList}. */
    GiantWasp() {
        super(PROTOTYPE, "giant wasp");
    }

    @Override
    protected SpeciesProfile profile() {
        return SpeciesProfile.builder()
                .mass(150.0)
                .speed(2.0)
                .vision(8.0)
                .radius(0.08)
                .hp(2.0)
                .level(1.2)
                .challenge(0.63)
                .strength(1.0)
                .dexterity(10.0)
                .intelligence(1.0)
                .body(new Body(false))
                .bloodColor(BloodColor.YELLOW)
                .naturalDamage(0.8, DamageTypes.PIERCING)
                .naturalReach(0.12)
                .naturalStrikeTime(0.7)
                .naturalProtection(new Protection(0.8, 0.5, 0.3))
                .skill("unarmed", 2.0)
                .skill("dodging", 4.0)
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
