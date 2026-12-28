package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.BloodColor;
import com.pessimisticit.scarcity.world.model.Body;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.mob.SpeciesProfile;
import java.util.Map;

/** The zombie: a {@link Shambler} of the {@link Undead}. */
public final class Zombie extends Shambler implements Undead {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "zombie";

    private static final Map<String, String> COLOURS = colours(
            "skin", "#7f8a6a",
            "hair", "#3a3a2a",
            "eyes", "#c8c8a0",
            "primary", "#4a4a3e",
            "secondary", "#5a5a48",
            "limbs", "#3a3a2e",
            "outline", "#14140c");

    /** For Jackson and {@link SpeciesList}. */
    Zombie() {
        super(PROTOTYPE, "zombie");
    }

    @Override
    protected SpeciesProfile profile() {
        return SpeciesProfile.builder()
                .mass(70_000.0)
                .speed(0.4)
                .vision(8.0)
                .radius(0.27)
                .hp(18.0)
                .level(2.4)
                .challenge(0.58)
                .strength(4.0)
                .dexterity(2.0)
                .intelligence(0.5)
                .body(new Body(true))
                .bloodColor(BloodColor.BLACK)
                .naturalDamage(2.2, new DamageTypes(0.3, 0.0, 0.7))
                .naturalReach(0.25)
                .naturalStrikeTime(1.5)
                .naturalProtection(new Protection(1.5, 2.5, 2.0))
                .skill("unarmed", 3.0)
                .skill("clubs", 1.0)
                .build();
    }

    @Override
    protected String intelligence() {
        return MICROBE;
    }

    @Override
    protected Map<String, String> colours() {
        return COLOURS;
    }

    /** It senses the living and drifts toward them. */
    @Override
    public boolean drifts() {
        return true;
    }
}
