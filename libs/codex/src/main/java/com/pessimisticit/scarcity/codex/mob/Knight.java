package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.BloodColor;
import com.pessimisticit.scarcity.world.model.Body;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.mob.SpeciesProfile;
import java.util.Map;

/** The knight, sworn to a lord long dead: a {@link Humanoid} of the {@link Outlaws}. */
public final class Knight extends Humanoid implements Outlaws {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "knight";

    private static final Map<String, String> COLOURS = colours(
            "skin", "#b08868",
            "hair", "#6a4a2a",
            "eyes", "#3a4a50",
            "primary", "#8a8f98",
            "secondary", "#2a4a8a",
            "limbs", "#5a5e66",
            "outline", "#0c0808");

    /** For Jackson and {@link SpeciesList}. */
    Knight() {
        super(PROTOTYPE, "knight");
    }

    @Override
    protected SpeciesProfile profile() {
        return SpeciesProfile.builder()
                .mass(100_000.0)
                .speed(1.1)
                .vision(16.0)
                .radius(0.28)
                .hp(39.8)
                .level(21.0)
                .challenge(0.56)
                .strength(10.4)
                .dexterity(10.5)
                .intelligence(12.0)
                .body(new Body(true))
                .bloodColor(BloodColor.RED)
                .naturalDamage(3.4, DamageTypes.BLUDGEONING)
                .naturalReach(0.25)
                .naturalStrikeTime(1.0)
                .skill("unarmed", 7.3)
                .skill("swords", 12.2)
                .skill("axes", 12.2)
                .skill("shields", 9.8)
                .skill("armour", 9.8)
                .skill("dodging", 4.9)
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
