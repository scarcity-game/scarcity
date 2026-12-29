package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.BloodColor;
import com.pessimisticit.scarcity.world.model.Body;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.mob.SpeciesProfile;
import java.util.Map;

/** The archdemon: a {@link Demon} of the {@link Demonic}. */
public final class Archdemon extends Demon implements Demonic {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "archdemon";

    private static final Map<String, String> COLOURS = colours(
            "body", "#4a0c10",
            "accent", "#f8c040",
            "detail", "#200406",
            "outline", "#080102");

    /** For Jackson and {@link SpeciesList}. */
    Archdemon() {
        super(PROTOTYPE, "archdemon");
    }

    @Override
    protected SpeciesProfile profile() {
        return SpeciesProfile.builder()
                .mass(700_000.0)
                .speed(1.6)
                .vision(20.0)
                .radius(1.0)
                .hp(158.0)
                .level(58.0)
                .challenge(0.44)
                .strength(28.0)
                .dexterity(20.0)
                .intelligence(24.0)
                .body(new Body(true))
                .bloodColor(BloodColor.BLACK)
                .naturalDamage(22.0, new DamageTypes(0.6, 0.2, 0.2))
                .naturalReach(0.75)
                .naturalStrikeTime(1.0)
                .naturalProtection(new Protection(21.0, 21.0, 17.0))
                .skill("unarmed", 28.0)
                .skill("swords", 30.0)
                .skill("dodging", 17.0)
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
