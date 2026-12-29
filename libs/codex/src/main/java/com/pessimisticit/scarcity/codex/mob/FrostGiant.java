package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.BloodColor;
import com.pessimisticit.scarcity.world.model.Body;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.mob.SpeciesProfile;
import java.util.Map;

/** The frost giant: a {@link Titan} of the {@link Giantkin}. */
public final class FrostGiant extends Titan implements Giantkin {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "frost-giant";

    private static final Map<String, String> COLOURS = colours(
            "skin", "#a8c4d8",
            "hair", "#e8eef2",
            "eyes", "#3a6a9a",
            "primary", "#4a5a70",
            "secondary", "#9ab0c4",
            "limbs", "#3e4a5e",
            "outline", "#141c24");

    /** For Jackson and {@link SpeciesList}. */
    FrostGiant() {
        super(PROTOTYPE, "frost giant");
    }

    @Override
    protected SpeciesProfile profile() {
        return SpeciesProfile.builder()
                .mass(600_000.0)
                .speed(0.95)
                .vision(14.0)
                .radius(1.0)
                .hp(55.0)
                .level(26.0)
                .challenge(0.15)
                .strength(14.0)
                .dexterity(5.0)
                .intelligence(4.0)
                .body(new Body(true))
                .bloodColor(BloodColor.BLUE)
                .naturalDamage(6.5, DamageTypes.BLUDGEONING)
                .naturalReach(0.7)
                .naturalStrikeTime(1.5)
                .naturalProtection(new Protection(4.0, 3.0, 5.0))
                .skill("unarmed", 9.0)
                .skill("axes", 11.0)
                .skill("hammers", 6.0)
                .skill("armour", 6.0)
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
