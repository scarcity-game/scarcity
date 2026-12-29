package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.BloodColor;
import com.pessimisticit.scarcity.world.model.Body;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.mob.SpeciesProfile;
import java.util.Map;

/** The fire giant: a {@link Titan} of the {@link Giantkin}. */
public final class FireGiant extends Titan implements Giantkin {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "fire-giant";

    private static final Map<String, String> COLOURS = colours(
            "skin", "#8a4a3a",
            "hair", "#f08a28",
            "eyes", "#f8d848",
            "primary", "#3a2a24",
            "secondary", "#b85a28",
            "limbs", "#30221e",
            "outline", "#140a06");

    /** For Jackson and {@link SpeciesList}. */
    FireGiant() {
        super(PROTOTYPE, "fire giant");
    }

    @Override
    protected SpeciesProfile profile() {
        return SpeciesProfile.builder()
                .mass(700_000.0)
                .speed(1.0)
                .vision(14.0)
                .radius(0.95)
                .hp(95.0)
                .level(35.0)
                .challenge(0.27)
                .strength(20.0)
                .dexterity(7.0)
                .intelligence(6.0)
                .body(new Body(true))
                .bloodColor(BloodColor.RED)
                .naturalDamage(10.0, DamageTypes.BLUDGEONING)
                .naturalReach(0.8)
                .naturalStrikeTime(1.4)
                .naturalProtection(new Protection(9.0, 8.0, 9.0))
                .skill("unarmed", 13.0)
                .skill("axes", 18.0)
                .skill("hammers", 14.0)
                .skill("armour", 11.0)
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
