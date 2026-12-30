package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.BloodColor;
import com.pessimisticit.scarcity.world.model.Body;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.mob.SpeciesProfile;
import java.util.Map;

/** The giant beetle: an {@link Beetle} of the {@link Swarm}. */
public final class GiantBeetle extends Beetle implements Swarm {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "giant-beetle";

    private static final Map<String, String> COLOURS = colours(
            "body", "#3a5a4a",
            "accent", "#7ac0a0",
            "detail", "#25382e",
            "outline", "#0a120e");

    /** For Jackson and {@link SpeciesList}. */
    GiantBeetle() {
        super(PROTOTYPE, "giant beetle");
    }

    @Override
    protected SpeciesProfile profile() {
        return SpeciesProfile.builder()
                .mass(6_000.0)
                .speed(0.7)
                .vision(8.0)
                .radius(0.25)
                .hp(12.0)
                .level(3.9)
                .challenge(0.18)
                .strength(3.5)
                .dexterity(3.0)
                .intelligence(1.0)
                .body(new Body(false))
                .bloodColor(BloodColor.YELLOW)
                .naturalDamage(2.2, new DamageTypes(0.6, 0.1, 0.3))
                .naturalReach(0.2)
                .naturalStrikeTime(1.2)
                .naturalProtection(new Protection(4.0, 3.0, 2.5))
                .skill("unarmed", 2.0)
                .skill("dodging", 1.0)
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
