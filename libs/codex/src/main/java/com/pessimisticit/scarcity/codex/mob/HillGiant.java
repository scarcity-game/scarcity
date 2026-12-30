package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.BloodColor;
import com.pessimisticit.scarcity.world.model.Body;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.mob.SpeciesProfile;
import java.util.Map;

/** The hill giant: a {@link Titan} of the {@link Giantkin}. */
public final class HillGiant extends Titan implements Giantkin {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "hill-giant";

    private static final Map<String, String> COLOURS = colours(
            "skin", "#c0946a",
            "hair", "#6a4528",
            "eyes", "#2a1c10",
            "primary", "#6a5a3c",
            "secondary", "#8a7a52",
            "limbs", "#5a4a32",
            "outline", "#201a0e");

    /** For Jackson and {@link SpeciesList}. */
    HillGiant() {
        super(PROTOTYPE, "hill giant");
    }

    @Override
    protected SpeciesProfile profile() {
        return SpeciesProfile.builder()
                .mass(450_000.0)
                .speed(0.9)
                .vision(14.0)
                .radius(0.85)
                .hp(44.0)
                .level(20.0)
                .challenge(0.11)
                .strength(12.0)
                .dexterity(4.0)
                .intelligence(2.0)
                .body(new Body(true))
                .bloodColor(BloodColor.RED)
                .naturalDamage(5.8, DamageTypes.BLUDGEONING)
                .naturalReach(0.7)
                .naturalStrikeTime(1.5)
                .naturalProtection(new Protection(3.0, 2.5, 3.0))
                .skill("unarmed", 8.0)
                .skill("clubs", 9.0)
                .skill("hammers", 5.0)
                .skill("armour", 3.0)
                .skill("dodging", 1.0)
                .skill("throwing", 8.0)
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
