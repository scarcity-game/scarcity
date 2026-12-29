package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.BloodColor;
import com.pessimisticit.scarcity.world.model.Body;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.mob.SpeciesProfile;
import java.util.Map;

/** The ghoul: a {@link Shambler} of the {@link Undead}. */
public final class Ghoul extends Shambler implements Undead {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "ghoul";

    private static final Map<String, String> COLOURS = colours(
            "skin", "#8a8a96",
            "hair", "#2a2a32",
            "eyes", "#e8e060",
            "primary", "#3e3e48",
            "secondary", "#5a4a5a",
            "limbs", "#32323a",
            "outline", "#101014");

    /** For Jackson and {@link SpeciesList}. */
    Ghoul() {
        super(PROTOTYPE, "ghoul");
    }

    @Override
    protected SpeciesProfile profile() {
        return SpeciesProfile.builder()
                .mass(55_000.0)
                .speed(1.2)
                .vision(12.0)
                .radius(0.27)
                .hp(15.0)
                .level(5.7)
                .challenge(0.63)
                .strength(3.5)
                .dexterity(7.0)
                .intelligence(2.0)
                .body(new Body(true))
                .bloodColor(BloodColor.BLACK)
                .naturalDamage(3.0, new DamageTypes(0.7, 0.3, 0.0))
                .naturalReach(0.25)
                .naturalStrikeTime(0.8)
                .naturalProtection(new Protection(1.0, 1.0, 1.0))
                .skill("unarmed", 5.0)
                .skill("dodging", 3.0)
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
