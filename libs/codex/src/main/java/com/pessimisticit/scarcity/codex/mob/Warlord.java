package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.BloodColor;
import com.pessimisticit.scarcity.world.model.Body;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.mob.SpeciesProfile;
import java.util.Map;

/** The warlord: a {@link Humanoid} of the {@link Outlaws}. */
public final class Warlord extends Humanoid implements Outlaws {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "warlord";

    private static final Map<String, String> COLOURS = colours(
            "skin", "#b08868",
            "hair", "#5a5450",
            "eyes", "#3a4a50",
            "primary", "#4a2024",
            "secondary", "#b8a468",
            "limbs", "#2a2422",
            "outline", "#0c0808");

    /** For Jackson and {@link SpeciesList}. */
    Warlord() {
        super(PROTOTYPE, "warlord");
    }

    @Override
    protected SpeciesProfile profile() {
        return SpeciesProfile.builder()
                .mass(100_000.0)
                .speed(1.1)
                .vision(16.0)
                .radius(0.28)
                .hp(74.0)
                .level(39.0)
                .challenge(0.63)
                .strength(16.0)
                .dexterity(13.0)
                .intelligence(12.0)
                .body(new Body(true))
                .bloodColor(BloodColor.RED)
                .naturalDamage(5.0, DamageTypes.BLUDGEONING)
                .naturalReach(0.25)
                .naturalStrikeTime(1.0)
                .skill("unarmed", 12.0)
                .skill("swords", 20.0)
                .skill("axes", 20.0)
                .skill("shields", 16.0)
                .skill("armour", 16.0)
                .skill("dodging", 8.0)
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
