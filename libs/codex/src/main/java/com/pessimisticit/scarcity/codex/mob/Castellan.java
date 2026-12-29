package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.BloodColor;
import com.pessimisticit.scarcity.world.model.Body;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.mob.SpeciesProfile;
import java.util.Map;

/** The castellan, who keeps the castle and its keys: a {@link Humanoid} of the {@link Outlaws}. */
public final class Castellan extends Humanoid implements Outlaws {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "castellan";

    private static final Map<String, String> COLOURS = colours(
            "skin", "#b08868",
            "hair", "#a8a49c",
            "eyes", "#3a4a50",
            "primary", "#2a2e4a",
            "secondary", "#d8b45a",
            "limbs", "#3a3e48",
            "outline", "#0c0808");

    /** For Jackson and {@link SpeciesList}. */
    Castellan() {
        super(PROTOTYPE, "castellan");
    }

    @Override
    protected SpeciesProfile profile() {
        return SpeciesProfile.builder()
                .mass(100_000.0)
                .speed(1.1)
                .vision(16.0)
                .radius(0.28)
                .hp(64.5)
                .level(34.0)
                .challenge(0.56)
                .strength(14.5)
                .dexterity(12.4)
                .intelligence(12.0)
                .body(new Body(true))
                .bloodColor(BloodColor.RED)
                .naturalDamage(4.6, DamageTypes.BLUDGEONING)
                .naturalReach(0.25)
                .naturalStrikeTime(1.0)
                .skill("unarmed", 10.8)
                .skill("swords", 17.9)
                .skill("axes", 17.9)
                .skill("shields", 14.3)
                .skill("armour", 14.3)
                .skill("dodging", 7.2)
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
