package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.mob.SpeciesProfile;
import java.util.Map;

/** The gazer: an {@link Eye} of the {@link Aberration}. */
public final class Gazer extends Eye implements Aberration {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "gazer";

    private static final Map<String, String> COLOURS = colours(
            "body", "#8a5a9a",
            "accent", "#f0e060",
            "detail", "#54386a",
            "outline", "#160e1c");

    /** For Jackson and {@link SpeciesList}. */
    Gazer() {
        super(PROTOTYPE, "gazer");
    }

    @Override
    protected SpeciesProfile profile() {
        return SpeciesProfile.builder()
                .mass(15_000.0)
                .speed(0.5)
                .vision(14.0)
                .radius(0.4)
                .hp(28.0)
                .level(13.0)
                .challenge(0.27)
                .strength(3.0)
                .dexterity(6.0)
                .intelligence(9.0)
                .naturalDamage(4.0, new DamageTypes(0.0, 0.5, 0.5))
                .naturalReach(0.3)
                .naturalStrikeTime(1.1)
                .naturalProtection(new Protection(2.0, 2.0, 2.0))
                .skill("unarmed", 5.0)
                .skill("dodging", 3.0)
                .build();
    }

    @Override
    protected String intelligence() {
        return BRAWLER;
    }

    @Override
    protected Map<String, String> colours() {
        return COLOURS;
    }
}
