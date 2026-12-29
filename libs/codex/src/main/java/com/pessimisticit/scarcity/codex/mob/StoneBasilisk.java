package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.BloodColor;
import com.pessimisticit.scarcity.world.model.Body;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.mob.SpeciesProfile;
import java.util.Map;

/** The stone basilisk: a {@link Lizard} of the {@link Reptile}. */
public final class StoneBasilisk extends Lizard implements Reptile {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "stone-basilisk";

    private static final Map<String, String> COLOURS = colours(
            "body", "#6e6a62",
            "accent", "#e8b848",
            "detail", "#4a4640",
            "outline", "#14120e");

    /** For Jackson and {@link SpeciesList}. */
    StoneBasilisk() {
        super(PROTOTYPE, "stone basilisk");
    }

    @Override
    protected SpeciesProfile profile() {
        return SpeciesProfile.builder()
                .mass(400_000.0)
                .speed(1.0)
                .vision(12.0)
                .radius(0.65)
                .hp(62.0)
                .level(28.0)
                .challenge(0.56)
                .strength(13.0)
                .dexterity(6.0)
                .intelligence(2.0)
                .body(new Body(true))
                .bloodColor(BloodColor.GREEN)
                .naturalDamage(10.0, new DamageTypes(0.2, 0.8, 0.0))
                .naturalReach(0.5)
                .naturalStrikeTime(1.3)
                .naturalProtection(new Protection(14.0, 12.0, 8.0))
                .skill("unarmed", 12.0)
                .skill("dodging", 4.0)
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
