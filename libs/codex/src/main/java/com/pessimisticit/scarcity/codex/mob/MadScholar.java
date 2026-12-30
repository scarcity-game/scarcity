package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.BloodColor;
import com.pessimisticit.scarcity.world.model.Body;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.mob.SpeciesProfile;
import java.util.Map;

/** The mad scholar, who read too long: a {@link Humanoid} of the {@link Outlaws}. */
public final class MadScholar extends Humanoid implements Outlaws {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "mad-scholar";

    private static final Map<String, String> COLOURS = colours(
            "skin", "#c89a78",
            "hair", "#8a867e",
            "eyes", "#7ad0c0",
            "primary", "#3a2a5a",
            "secondary", "#b8a468",
            "limbs", "#2e2a26",
            "outline", "#0e0c08");

    /** For Jackson and {@link SpeciesList}. */
    MadScholar() {
        super(PROTOTYPE, "mad scholar");
    }

    @Override
    protected SpeciesProfile profile() {
        return SpeciesProfile.builder()
                .mass(85_000.0)
                .speed(0.95)
                .vision(12.0)
                .radius(0.28)
                .hp(36.8)
                .level(17.0)
                .challenge(0.4)
                .strength(7.7)
                .dexterity(6.8)
                .intelligence(14.0)
                .body(new Body(true))
                .bloodColor(BloodColor.RED)
                .naturalDamage(3.0, DamageTypes.BLUDGEONING)
                .naturalReach(0.25)
                .naturalStrikeTime(1.0)
                .skill("unarmed", 5.3)
                .skill("staves", 10.6)
                .skill("daggers", 10.6)
                .skill("shields", 6.6)
                .skill("armour", 4.0)
                .skill("dodging", 5.3)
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
