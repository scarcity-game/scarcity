package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.BloodColor;
import com.pessimisticit.scarcity.world.model.Body;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.mob.SpeciesProfile;
import java.util.Map;

/** The giant scorpion: an {@link Arachnid} of the {@link Swarm}. */
public final class GiantScorpion extends Arachnid implements Swarm {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "giant-scorpion";

    private static final Map<String, String> COLOURS = colours(
            "body", "#a88a4a",
            "accent", "#e8c860",
            "detail", "#6a5430",
            "outline", "#1c1608");

    /** For Jackson and {@link SpeciesList}. */
    GiantScorpion() {
        super(PROTOTYPE, "giant scorpion");
    }

    @Override
    protected SpeciesProfile profile() {
        return SpeciesProfile.builder()
                .mass(30_000.0)
                .speed(1.0)
                .vision(8.0)
                .radius(0.4)
                .hp(18.0)
                .level(5.5)
                .challenge(0.82)
                .strength(4.0)
                .dexterity(5.0)
                .intelligence(1.0)
                .body(new Body(false))
                .bloodColor(BloodColor.YELLOW)
                .naturalDamage(3.4, new DamageTypes(0.3, 0.7, 0.0))
                .naturalReach(0.4)
                .naturalStrikeTime(1.1)
                .naturalProtection(new Protection(5.0, 4.0, 2.5))
                .skill("unarmed", 4.0)
                .skill("dodging", 1.0)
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

    /** It is hard to scare. */
    @Override
    public double fleesBelow() {
        return 0.2;
    }
}
