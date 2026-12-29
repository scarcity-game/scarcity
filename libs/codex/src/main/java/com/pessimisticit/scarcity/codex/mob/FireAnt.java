package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.BloodColor;
import com.pessimisticit.scarcity.world.model.Body;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.mob.SpeciesProfile;
import java.util.Map;

/** The fire ant: an {@link Ant} of the {@link Swarm}. */
public final class FireAnt extends Ant implements Swarm {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "fire-ant";

    private static final Map<String, String> COLOURS = colours(
            "body", "#b8402a",
            "accent", "#e87a3a",
            "detail", "#6a2418",
            "outline", "#1c0a06");

    /** For Jackson and {@link SpeciesList}. */
    FireAnt() {
        super(PROTOTYPE, "fire ant");
    }

    @Override
    protected SpeciesProfile profile() {
        return SpeciesProfile.builder()
                .mass(80.0)
                .speed(1.4)
                .vision(8.0)
                .radius(0.06)
                .hp(2.0)
                .level(0.76)
                .challenge(0.14)
                .strength(0.6)
                .dexterity(7.0)
                .intelligence(1.0)
                .body(new Body(false))
                .bloodColor(BloodColor.YELLOW)
                .naturalDamage(0.7, new DamageTypes(0.2, 0.8, 0.0))
                .naturalReach(0.08)
                .naturalStrikeTime(0.7)
                .naturalProtection(new Protection(0.6, 0.4, 0.2))
                .skill("unarmed", 1.5)
                .skill("dodging", 2.0)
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
