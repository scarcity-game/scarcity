package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.BloodColor;
import com.pessimisticit.scarcity.world.model.Body;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.mob.SpeciesProfile;
import java.util.List;
import java.util.Map;

/** The imp: a {@link Demon} of the {@link Demonic}. */
public final class Imp extends Demon implements Demonic {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "imp";

    private static final Map<String, String> COLOURS = colours(
            "body", "#b04a3a",
            "accent", "#f2b84a",
            "detail", "#7a3a5a",
            "outline", "#1d0a08");

    /** For Jackson and {@link SpeciesList}. */
    Imp() {
        super(PROTOTYPE, "imp");
    }

    @Override
    protected SpeciesProfile profile() {
        return SpeciesProfile.builder()
                .mass(12_000.0)
                .speed(1.3)
                .vision(10.0)
                .radius(0.2)
                .hp(6.0)
                .level(2.4)
                .challenge(0.52)
                .strength(2.0)
                .dexterity(8.0)
                .intelligence(4.0)
                .body(new Body(true))
                .bloodColor(BloodColor.BLACK)
                .naturalDamage(1.5, DamageTypes.SLASHING)
                .naturalReach(0.25)
                .naturalStrikeTime(0.9)
                .naturalProtection(new Protection(0.5, 0.5, 0.5))
                .skill("unarmed", 3.0)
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

    @Override
    protected List<String> voices() {
        return List.of("cackle");
    }
}
