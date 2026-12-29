package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.BloodColor;
import com.pessimisticit.scarcity.world.model.Body;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.mob.SpeciesProfile;
import java.util.Map;

/** The young ogre: a {@link Giant} of the {@link Giantkin}. */
public final class YoungOgre extends Giant implements Giantkin {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "young-ogre";

    private static final Map<String, String> COLOURS = colours(
            "body", "#8a8a5a",
            "accent", "#c8b27a",
            "detail", "#a08a64",
            "outline", "#1b1a10");

    /** For Jackson and {@link SpeciesList}. */
    YoungOgre() {
        super(PROTOTYPE, "young ogre");
    }

    @Override
    protected SpeciesProfile profile() {
        return SpeciesProfile.builder()
                .mass(150_000.0)
                .speed(0.7)
                .vision(10.0)
                .radius(0.45)
                .hp(10.0)
                .level(3.1)
                .challenge(0.42)
                .strength(5.0)
                .dexterity(3.0)
                .intelligence(1.0)
                .body(new Body(true))
                .bloodColor(BloodColor.RED)
                .naturalDamage(2.8, DamageTypes.BLUDGEONING)
                .naturalReach(0.6)
                .naturalStrikeTime(1.4)
                .naturalProtection(new Protection(2.0, 1.5, 1.5))
                .skill("unarmed", 4.0)
                .skill("clubs", 2.0)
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
