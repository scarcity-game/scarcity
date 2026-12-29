package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.BloodColor;
import com.pessimisticit.scarcity.world.model.Body;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.mob.SpeciesProfile;
import java.util.Map;

/** The bandit captain: a {@link Humanoid} of the {@link Outlaws}. */
public final class BanditCaptain extends Humanoid implements Outlaws {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "bandit-captain";

    private static final Map<String, String> COLOURS = colours(
            "skin", "#c89a78",
            "hair", "#1a1410",
            "eyes", "#2a3a3a",
            "primary", "#2a3a5a",
            "secondary", "#c8a040",
            "limbs", "#2e2a26",
            "outline", "#0e0c08");

    /** For Jackson and {@link SpeciesList}. */
    BanditCaptain() {
        super(PROTOTYPE, "bandit captain");
    }

    @Override
    protected SpeciesProfile profile() {
        return SpeciesProfile.builder()
                .mass(85_000.0)
                .speed(0.95)
                .vision(12.0)
                .radius(0.28)
                .hp(26.0)
                .level(12.0)
                .challenge(0.53)
                .strength(6.0)
                .dexterity(6.0)
                .intelligence(5.0)
                .body(new Body(true))
                .bloodColor(BloodColor.RED)
                .naturalDamage(2.4, DamageTypes.BLUDGEONING)
                .naturalReach(0.25)
                .naturalStrikeTime(1.0)
                .skill("unarmed", 4.0)
                .skill("swords", 8.0)
                .skill("shields", 5.0)
                .skill("armour", 3.0)
                .skill("dodging", 4.0)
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
