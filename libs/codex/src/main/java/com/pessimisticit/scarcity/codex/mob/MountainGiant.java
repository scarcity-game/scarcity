package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.BloodColor;
import com.pessimisticit.scarcity.world.model.Body;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.mob.SpeciesProfile;
import java.util.Map;

/** The mountain giant: a {@link Titan} of the {@link Giantkin}. */
public final class MountainGiant extends Titan implements Giantkin {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "mountain-giant";

    private static final Map<String, String> COLOURS = colours(
            "skin", "#7a746a",
            "hair", "#4a4640",
            "eyes", "#d8b050",
            "primary", "#3a342c",
            "secondary", "#6a5a44",
            "limbs", "#2e2a24",
            "outline", "#0c0a08");

    /** For Jackson and {@link SpeciesList}. */
    MountainGiant() {
        super(PROTOTYPE, "mountain giant");
    }

    @Override
    protected SpeciesProfile profile() {
        return SpeciesProfile.builder()
                .mass(2_000_000.0)
                .speed(0.95)
                .vision(14.0)
                .radius(1.25)
                .hp(190.0)
                .level(51.0)
                .challenge(0.49)
                .strength(34.0)
                .dexterity(10.0)
                .intelligence(6.0)
                .body(new Body(true))
                .bloodColor(BloodColor.RED)
                .naturalDamage(18.0, DamageTypes.BLUDGEONING)
                .naturalReach(1.0)
                .naturalStrikeTime(1.5)
                .naturalProtection(new Protection(16.0, 15.0, 15.0))
                .skill("unarmed", 20.0)
                .skill("clubs", 35.0)
                .skill("hammers", 35.0)
                .skill("armour", 14.0)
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
