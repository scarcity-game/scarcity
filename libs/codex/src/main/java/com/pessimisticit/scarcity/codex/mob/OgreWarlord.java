package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.BloodColor;
import com.pessimisticit.scarcity.world.model.Body;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.mob.SpeciesProfile;
import java.util.Map;

/** The ogre warlord: a {@link Giant} of the {@link Giantkin}. */
public final class OgreWarlord extends Giant implements Giantkin {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "ogre-warlord";

    private static final Map<String, String> COLOURS = colours(
            "body", "#7a6a3a",
            "accent", "#d84a3a",
            "detail", "#584a2a",
            "outline", "#1a140a");

    /** For Jackson and {@link SpeciesList}. */
    OgreWarlord() {
        super(PROTOTYPE, "ogre warlord");
    }

    @Override
    protected SpeciesProfile profile() {
        return SpeciesProfile.builder()
                .mass(300_000.0)
                .speed(0.85)
                .vision(12.0)
                .radius(0.65)
                .hp(34.0)
                .level(15.0)
                .challenge(0.21)
                .strength(9.0)
                .dexterity(4.0)
                .intelligence(2.0)
                .body(new Body(true))
                .bloodColor(BloodColor.RED)
                .naturalDamage(4.6, DamageTypes.BLUDGEONING)
                .naturalReach(0.6)
                .naturalStrikeTime(1.4)
                .naturalProtection(new Protection(3.0, 2.5, 2.5))
                .skill("unarmed", 6.0)
                .skill("hammers", 7.0)
                .skill("clubs", 6.0)
                .skill("armour", 2.0)
                .skill("dodging", 1.0)
                .skill("throwing", 5.0)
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
