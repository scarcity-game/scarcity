package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.BloodColor;
import com.pessimisticit.scarcity.world.model.Body;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.mob.SpeciesProfile;
import java.util.List;
import java.util.Map;

/** The lion: a {@link Feline} of the {@link Beast}. */
public final class Lion extends Feline implements Beast {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "lion";

    private static final Map<String, String> COLOURS = colours(
            "body", "#c8a050",
            "accent", "#f0d888",
            "detail", "#8a6a30",
            "outline", "#201808");

    /** For Jackson and {@link SpeciesList}. */
    Lion() {
        super(PROTOTYPE, "lion");
    }

    @Override
    protected SpeciesProfile profile() {
        return SpeciesProfile.builder()
                .mass(180_000.0)
                .speed(2.0)
                .vision(12.0)
                .radius(0.45)
                .hp(26.0)
                .level(13.0)
                .challenge(0.47)
                .strength(8.0)
                .dexterity(8.0)
                .intelligence(2.0)
                .body(new Body(true))
                .bloodColor(BloodColor.RED)
                .naturalDamage(4.8, new DamageTypes(0.6, 0.4, 0.0))
                .naturalReach(0.4)
                .naturalStrikeTime(1.0)
                .naturalProtection(new Protection(2.5, 2.0, 2.0))
                .skill("unarmed", 7.0)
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

    /** It hunts with others of its species. */
    @Override
    public boolean packs() {
        return true;
    }

    @Override
    protected List<String> voices() {
        return List.of("roar");
    }
}
