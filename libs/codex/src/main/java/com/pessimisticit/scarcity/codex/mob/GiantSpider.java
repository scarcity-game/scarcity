package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.BloodColor;
import com.pessimisticit.scarcity.world.model.Body;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.mob.SpeciesProfile;
import java.util.Map;

/** The giant spider: an {@link Arachnid} of the {@link Swarm}. */
public final class GiantSpider extends Arachnid implements Swarm {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "giant-spider";

    private static final Map<String, String> COLOURS = colours(
            "body", "#4a3a4a",
            "accent", "#c84a6a",
            "detail", "#2a1f2e",
            "outline", "#100a12");

    /** For Jackson and {@link SpeciesList}. */
    GiantSpider() {
        super(PROTOTYPE, "giant spider");
    }

    @Override
    protected SpeciesProfile profile() {
        return SpeciesProfile.builder()
                .mass(20_000.0)
                .speed(1.4)
                .vision(10.0)
                .radius(0.35)
                .hp(13.0)
                .level(5.7)
                .challenge(0.62)
                .strength(3.0)
                .dexterity(8.0)
                .intelligence(2.0)
                .body(new Body(false))
                .bloodColor(BloodColor.GREEN)
                .naturalDamage(2.8, DamageTypes.PIERCING)
                .naturalReach(0.3)
                .naturalStrikeTime(1.0)
                .naturalProtection(new Protection(1.5, 1.0, 0.8))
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
}
