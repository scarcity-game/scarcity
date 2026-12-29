package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.BloodColor;
import com.pessimisticit.scarcity.world.model.Body;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.mob.SpeciesProfile;
import java.util.Map;

/** The hellhound: a {@link Canine} of the {@link Demonic}. */
public final class Hellhound extends Canine implements Demonic {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "hellhound";

    private static final Map<String, String> COLOURS = colours(
            "body", "#3a1c18",
            "accent", "#ff7a30",
            "detail", "#200e0c",
            "outline", "#080302");

    /** For Jackson and {@link SpeciesList}. */
    Hellhound() {
        super(PROTOTYPE, "hellhound");
    }

    @Override
    protected SpeciesProfile profile() {
        return SpeciesProfile.builder()
                .mass(180_000.0)
                .speed(2.2)
                .vision(16.0)
                .radius(0.55)
                .hp(62.0)
                .level(38.0)
                .challenge(0.59)
                .strength(14.0)
                .dexterity(15.0)
                .intelligence(4.0)
                .body(new Body(true))
                .bloodColor(BloodColor.BLACK)
                .naturalDamage(10.0, DamageTypes.PIERCING)
                .naturalReach(0.45)
                .naturalStrikeTime(0.9)
                .naturalProtection(new Protection(9.0, 8.0, 7.0))
                .skill("unarmed", 15.0)
                .skill("dodging", 9.0)
                .build();
    }

    @Override
    protected String intelligence() {
        return PREDATOR;
    }

    @Override
    protected Map<String, String> colours() {
        return COLOURS;
    }
}
