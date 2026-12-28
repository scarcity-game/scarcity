package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.BloodColor;
import com.pessimisticit.scarcity.world.model.Body;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.mob.SpeciesProfile;
import java.util.Map;

/** The kobold warrior: a {@link Smallfolk} of the {@link Goblinkin}. */
public final class KoboldWarrior extends Smallfolk implements Goblinkin {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "kobold-warrior";

    private static final Map<String, String> COLOURS = colours(
            "body", "#8a4a2a",
            "accent", "#e8c840",
            "detail", "#5a7a40",
            "outline", "#1c1008");

    /** For Jackson and {@link SpeciesList}. */
    KoboldWarrior() {
        super(PROTOTYPE, "kobold warrior");
    }

    @Override
    protected SpeciesProfile profile() {
        return SpeciesProfile.builder()
                .mass(28_000.0)
                .speed(0.85)
                .vision(10.0)
                .radius(0.2)
                .hp(9.0)
                .level(2.2)
                .challenge(0.68)
                .strength(2.2)
                .dexterity(5.0)
                .intelligence(2.0)
                .body(new Body(true))
                .bloodColor(BloodColor.RED)
                .naturalDamage(1.4, DamageTypes.BLUDGEONING)
                .naturalReach(0.25)
                .naturalStrikeTime(1.0)
                .naturalProtection(new Protection(1.5, 1.0, 0.7))
                .skill("unarmed", 2.0)
                .skill("spears", 2.0)
                .skill("daggers", 2.0)
                .skill("shields", 1.0)
                .skill("dodging", 2.0)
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
