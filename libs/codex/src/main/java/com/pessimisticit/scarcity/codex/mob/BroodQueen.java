package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.BloodColor;
import com.pessimisticit.scarcity.world.model.Body;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.mob.SpeciesProfile;
import java.util.Map;

/** The brood queen: a {@link Arachnid} of the {@link Swarm}. */
public final class BroodQueen extends Arachnid implements Swarm {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "brood-queen";

    private static final Map<String, String> COLOURS = colours(
            "body", "#2e2a3a",
            "accent", "#d8d040",
            "detail", "#1c1826",
            "outline", "#08060c");

    /** For Jackson and {@link SpeciesList}. */
    BroodQueen() {
        super(PROTOTYPE, "brood queen");
    }

    @Override
    protected SpeciesProfile profile() {
        return SpeciesProfile.builder()
                .mass(250_000.0)
                .speed(1.5)
                .vision(12.0)
                .radius(0.7)
                .hp(58.0)
                .level(31.0)
                .challenge(0.54)
                .strength(11.0)
                .dexterity(10.0)
                .intelligence(3.0)
                .body(new Body(false))
                .bloodColor(BloodColor.GREEN)
                .naturalDamage(9.5, DamageTypes.PIERCING)
                .naturalReach(0.55)
                .naturalStrikeTime(0.95)
                .naturalProtection(new Protection(9.0, 7.0, 5.0))
                .skill("unarmed", 14.0)
                .skill("dodging", 7.0)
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
}
