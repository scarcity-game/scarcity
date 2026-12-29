package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.BloodColor;
import com.pessimisticit.scarcity.world.model.Body;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.mob.SpeciesProfile;
import java.util.Map;

/** The man-at-arms, who holds a castle for whoever pays: a {@link Humanoid} of the {@link Outlaws}. */
public final class ManAtArms extends Humanoid implements Outlaws {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "man-at-arms";

    private static final Map<String, String> COLOURS = colours(
            "skin", "#c89a78",
            "hair", "#4a3a2a",
            "eyes", "#2a3a3a",
            "primary", "#5a5e66",
            "secondary", "#8a2a2a",
            "limbs", "#2e2a26",
            "outline", "#0e0c08");

    /** For Jackson and {@link SpeciesList}. */
    ManAtArms() {
        super(PROTOTYPE, "man at arms");
    }

    @Override
    protected SpeciesProfile profile() {
        return SpeciesProfile.builder()
                .mass(85_000.0)
                .speed(0.95)
                .vision(12.0)
                .radius(0.28)
                .hp(21.7)
                .level(10.0)
                .challenge(0.4)
                .strength(5.3)
                .dexterity(5.6)
                .intelligence(5.0)
                .body(new Body(true))
                .bloodColor(BloodColor.RED)
                .naturalDamage(2.2, DamageTypes.BLUDGEONING)
                .naturalReach(0.25)
                .naturalStrikeTime(1.0)
                .skill("unarmed", 3.5)
                .skill("swords", 6.9)
                .skill("shields", 4.3)
                .skill("armour", 2.6)
                .skill("dodging", 3.5)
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
