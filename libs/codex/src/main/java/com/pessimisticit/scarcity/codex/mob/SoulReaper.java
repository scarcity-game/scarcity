package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.mob.SpeciesProfile;
import java.util.Map;

/** The soul reaper: a {@link Spectre} of the {@link Undead}. */
public final class SoulReaper extends Spectre implements Undead {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "soul-reaper";

    private static final Map<String, String> COLOURS = colours(
            "body", "#20202c",
            "accent", "#70f0c0",
            "detail", "#101018",
            "outline", "#030306");

    /** For Jackson and {@link SpeciesList}. */
    SoulReaper() {
        super(PROTOTYPE, "soul reaper");
    }

    @Override
    protected SpeciesProfile profile() {
        return SpeciesProfile.builder()
                .mass(4_000.0)
                .speed(1.5)
                .vision(18.0)
                .radius(0.35)
                .hp(70.0)
                .level(44.0)
                .challenge(0.55)
                .strength(12.0)
                .dexterity(18.0)
                .intelligence(12.0)
                .naturalDamage(12.5, DamageTypes.SLASHING)
                .naturalReach(0.6)
                .naturalStrikeTime(1.0)
                .naturalProtection(new Protection(15.0, 16.0, 13.0))
                .skill("unarmed", 18.0)
                .skill("dodging", 17.0)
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
