package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.mob.SpeciesProfile;
import java.util.List;
import java.util.Map;

/** The ghost: a {@link Spectre} of the {@link Undead}. */
public final class Ghost extends Spectre implements Undead {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "ghost";

    private static final Map<String, String> COLOURS = colours(
            "body", "#9ca8b8",
            "accent", "#7ae0d0",
            "detail", "#2c323c",
            "outline", "#101216");

    /** For Jackson and {@link SpeciesList}. */
    Ghost() {
        super(PROTOTYPE, "ghost");
    }

    @Override
    protected SpeciesProfile profile() {
        return SpeciesProfile.builder()
                .mass(100.0)
                .speed(0.9)
                .vision(12.0)
                .radius(0.25)
                .hp(5.0)
                .level(2.4)
                .challenge(0.21)
                .strength(1.5)
                .dexterity(6.0)
                .intelligence(3.0)
                .naturalDamage(1.1, DamageTypes.SLASHING)
                .naturalReach(0.3)
                .naturalStrikeTime(1.0)
                .skill("unarmed", 2.0)
                .skill("daggers", 1.0)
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

    @Override
    protected List<String> voices() {
        return List.of("moan");
    }
}
