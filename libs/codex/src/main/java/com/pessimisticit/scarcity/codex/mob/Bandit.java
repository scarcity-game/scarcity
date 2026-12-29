package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.BloodColor;
import com.pessimisticit.scarcity.world.model.Body;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.mob.SpeciesProfile;
import java.util.Map;

/** The bandit: a {@link Humanoid} of the {@link Outlaws}. */
public final class Bandit extends Humanoid implements Outlaws {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "bandit";

    private static final Map<String, String> COLOURS = colours(
            "skin", "#d0a888",
            "hair", "#2a2018",
            "eyes", "#2a3a4a",
            "primary", "#5a4a32",
            "secondary", "#3a5a6a",
            "limbs", "#3e3428",
            "outline", "#16120c");

    /** For Jackson and {@link SpeciesList}. */
    Bandit() {
        super(PROTOTYPE, "bandit");
    }

    @Override
    protected SpeciesProfile profile() {
        return SpeciesProfile.builder()
                .mass(75_000.0)
                .speed(0.95)
                .vision(10.0)
                .radius(0.28)
                .hp(15.0)
                .level(5.7)
                .challenge(0.26)
                .strength(4.5)
                .dexterity(5.0)
                .intelligence(3.0)
                .body(new Body(true))
                .bloodColor(BloodColor.RED)
                .naturalDamage(1.8, DamageTypes.BLUDGEONING)
                .naturalReach(0.25)
                .naturalStrikeTime(1.0)
                .skill("unarmed", 3.0)
                .skill("swords", 4.0)
                .skill("shields", 3.0)
                .skill("armour", 1.0)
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
