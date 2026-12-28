package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.BloodColor;
import com.pessimisticit.scarcity.world.model.Body;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.mob.SpeciesProfile;
import java.util.Map;

/** The cave spider: a {@link Arachnid} of the {@link Swarm}. */
public final class CaveSpider extends Arachnid implements Swarm {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "cave-spider";

    private static final Map<String, String> COLOURS = colours(
            "body", "#5a4a3c",
            "accent", "#b8452e",
            "detail", "#3a2e24",
            "outline", "#15100b");

    /** For Jackson and {@link SpeciesList}. */
    CaveSpider() {
        super(PROTOTYPE, "cave spider");
    }

    @Override
    protected SpeciesProfile profile() {
        return SpeciesProfile.builder()
                .mass(3_000.0)
                .speed(1.3)
                .vision(8.0)
                .radius(0.2)
                .hp(4.0)
                .level(1.5)
                .challenge(0.56)
                .strength(1.8)
                .dexterity(9.0)
                .intelligence(1.0)
                .body(new Body(false))
                .bloodColor(BloodColor.YELLOW)
                .naturalDamage(1.3, DamageTypes.PIERCING)
                .naturalReach(0.2)
                .naturalStrikeTime(1.0)
                .naturalProtection(new Protection(1.0, 0.6, 0.4))
                .skill("unarmed", 2.0)
                .skill("dodging", 2.0)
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
