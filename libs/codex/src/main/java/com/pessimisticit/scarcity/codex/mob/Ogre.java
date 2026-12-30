package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.BloodColor;
import com.pessimisticit.scarcity.world.model.Body;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.mob.SpeciesProfile;
import java.util.Map;

/** The ogre: a {@link Giant} of the {@link Giantkin}. */
public final class Ogre extends Giant implements Giantkin {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "ogre";

    private static final Map<String, String> COLOURS = colours(
            "body", "#8a7a4a",
            "accent", "#d8c07a",
            "detail", "#6a5a38",
            "outline", "#1c180c");

    /** For Jackson and {@link SpeciesList}. */
    Ogre() {
        super(PROTOTYPE, "ogre");
    }

    @Override
    protected SpeciesProfile profile() {
        return SpeciesProfile.builder()
                .mass(250_000.0)
                .speed(0.8)
                .vision(10.0)
                .radius(0.55)
                .hp(22.0)
                .level(7.5)
                .challenge(0.33)
                .strength(6.5)
                .dexterity(3.0)
                .intelligence(1.0)
                .body(new Body(true))
                .bloodColor(BloodColor.RED)
                .naturalDamage(3.6, DamageTypes.BLUDGEONING)
                .naturalReach(0.6)
                .naturalStrikeTime(1.4)
                .naturalProtection(new Protection(2.5, 2.0, 2.0))
                .skill("unarmed", 5.0)
                .skill("clubs", 5.0)
                .skill("dodging", 1.0)
                .skill("throwing", 3.0)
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
