package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.BloodColor;
import com.pessimisticit.scarcity.world.model.Body;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.mob.SpeciesProfile;
import java.util.Map;

/** The grave lord: a {@link Humanoid} of the {@link Undead}. */
public final class GraveLord extends Humanoid implements Undead {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "grave-lord";

    private static final Map<String, String> COLOURS = colours(
            "skin", "#8a9a90",
            "hair", "#1c1e22",
            "eyes", "#7af0c0",
            "primary", "#1e222c",
            "secondary", "#a88a3a",
            "limbs", "#181c24",
            "outline", "#06080c");

    /** For Jackson and {@link SpeciesList}. */
    GraveLord() {
        super(PROTOTYPE, "grave lord");
    }

    @Override
    protected SpeciesProfile profile() {
        return SpeciesProfile.builder()
                .mass(90_000.0)
                .speed(0.95)
                .vision(14.0)
                .radius(0.29)
                .hp(60.0)
                .level(30.0)
                .challenge(0.35)
                .strength(11.0)
                .dexterity(8.0)
                .intelligence(10.0)
                .body(new Body(true))
                .bloodColor(BloodColor.BLACK)
                .naturalDamage(5.0, new DamageTypes(0.5, 0.1, 0.4))
                .naturalReach(0.3)
                .naturalStrikeTime(1.0)
                .naturalProtection(new Protection(6.0, 9.0, 4.0))
                .skill("unarmed", 9.0)
                .skill("swords", 15.0)
                .skill("shields", 9.0)
                .skill("armour", 9.0)
                .skill("dodging", 5.0)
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
