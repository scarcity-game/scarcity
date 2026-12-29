package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.BloodColor;
import com.pessimisticit.scarcity.world.model.Body;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.mob.SpeciesProfile;
import java.util.Map;

/** The storm giant: a {@link Titan} of the {@link Giantkin}. */
public final class StormGiant extends Titan implements Giantkin {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "storm-giant";

    private static final Map<String, String> COLOURS = colours(
            "skin", "#6a7a90",
            "hair", "#d8dce4",
            "eyes", "#a8d8f0",
            "primary", "#2c3448",
            "secondary", "#9a8a58",
            "limbs", "#242a38",
            "outline", "#080a10");

    /** For Jackson and {@link SpeciesList}. */
    StormGiant() {
        super(PROTOTYPE, "storm giant");
    }

    @Override
    protected SpeciesProfile profile() {
        return SpeciesProfile.builder()
                .mass(900_000.0)
                .speed(1.1)
                .vision(16.0)
                .radius(1.0)
                .hp(130.0)
                .level(43.0)
                .challenge(0.24)
                .strength(26.0)
                .dexterity(11.0)
                .intelligence(12.0)
                .body(new Body(true))
                .bloodColor(BloodColor.RED)
                .naturalDamage(12.0, DamageTypes.BLUDGEONING)
                .naturalReach(0.85)
                .naturalStrikeTime(1.35)
                .naturalProtection(new Protection(11.0, 10.0, 11.0))
                .skill("unarmed", 16.0)
                .skill("swords", 27.0)
                .skill("hammers", 27.0)
                .skill("armour", 15.0)
                .skill("dodging", 6.0)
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
