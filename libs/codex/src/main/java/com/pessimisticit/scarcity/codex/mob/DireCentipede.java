package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.BloodColor;
import com.pessimisticit.scarcity.world.model.Body;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.mob.SpeciesProfile;
import java.util.Map;

/** The dire centipede: a {@link Centipede} of the {@link Swarm}. */
public final class DireCentipede extends Centipede implements Swarm {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "dire-centipede";

    private static final Map<String, String> COLOURS = colours(
            "body", "#5a2430",
            "accent", "#d89038",
            "detail", "#341218",
            "outline", "#100508");

    /** For Jackson and {@link SpeciesList}. */
    DireCentipede() {
        super(PROTOTYPE, "dire centipede");
    }

    @Override
    protected SpeciesProfile profile() {
        return SpeciesProfile.builder()
                .mass(700_000.0)
                .speed(1.9)
                .vision(12.0)
                .radius(0.85)
                .hp(92.0)
                .level(45.0)
                .challenge(0.64)
                .strength(17.0)
                .dexterity(14.0)
                .intelligence(1.0)
                .body(new Body(false))
                .bloodColor(BloodColor.YELLOW)
                .naturalDamage(13.0, new DamageTypes(0.2, 0.8, 0.0))
                .naturalReach(0.6)
                .naturalStrikeTime(0.85)
                .naturalProtection(new Protection(17.0, 15.0, 9.0))
                .skill("unarmed", 18.0)
                .skill("dodging", 9.0)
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
