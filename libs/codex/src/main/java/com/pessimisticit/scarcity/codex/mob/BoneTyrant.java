package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.mob.SpeciesProfile;
import java.util.Map;

/** The bone tyrant: a {@link Skeletal} of the {@link Undead}. */
public final class BoneTyrant extends Skeletal implements Undead {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "bone-tyrant";

    private static final Map<String, String> COLOURS = colours(
            "body", "#d8d0b0",
            "accent", "#8a40e0",
            "detail", "#8a8468",
            "outline", "#18160e");

    /** For Jackson and {@link SpeciesList}. */
    BoneTyrant() {
        super(PROTOTYPE, "bone tyrant");
    }

    @Override
    protected SpeciesProfile profile() {
        return SpeciesProfile.builder()
                .mass(30_000.0)
                .speed(0.95)
                .vision(14.0)
                .radius(0.4)
                .hp(78.0)
                .level(39.0)
                .challenge(0.63)
                .strength(16.0)
                .dexterity(10.0)
                .intelligence(6.0)
                .naturalDamage(8.0, DamageTypes.BLUDGEONING)
                .naturalReach(0.4)
                .naturalStrikeTime(1.0)
                .naturalProtection(new Protection(9.0, 20.0, 3.0))
                .skill("unarmed", 14.0)
                .skill("swords", 21.0)
                .skill("shields", 15.0)
                .skill("armour", 15.0)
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
