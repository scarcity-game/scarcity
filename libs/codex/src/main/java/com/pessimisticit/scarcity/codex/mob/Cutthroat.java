package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.BloodColor;
import com.pessimisticit.scarcity.world.model.Body;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.mob.SpeciesProfile;
import java.util.Map;

/** The cutthroat: a {@link Humanoid} of the {@link Outlaws}. */
public final class Cutthroat extends Humanoid implements Outlaws {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "cutthroat";

    private static final Map<String, String> COLOURS = colours(
            "skin", "#d8b08c",
            "hair", "#3a2a1c",
            "eyes", "#3a2a1a",
            "primary", "#4a4a3a",
            "secondary", "#7a3a2a",
            "limbs", "#3a3428",
            "outline", "#1a140e");

    /** For Jackson and {@link SpeciesList}. */
    Cutthroat() {
        super(PROTOTYPE, "cutthroat");
    }

    @Override
    protected SpeciesProfile profile() {
        return SpeciesProfile.builder()
                .mass(70_000.0)
                .speed(1.0)
                .vision(10.0)
                .radius(0.27)
                .hp(10.0)
                .level(3.1)
                .challenge(0.31)
                .strength(3.0)
                .dexterity(6.0)
                .intelligence(3.0)
                .body(new Body(true))
                .bloodColor(BloodColor.RED)
                .naturalDamage(1.6, DamageTypes.BLUDGEONING)
                .naturalReach(0.25)
                .naturalStrikeTime(1.0)
                .skill("unarmed", 2.0)
                .skill("daggers", 4.0)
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
