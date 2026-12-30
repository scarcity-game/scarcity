package com.pessimisticit.scarcity.codex.mob;

import com.pessimisticit.scarcity.world.model.BloodColor;
import com.pessimisticit.scarcity.world.model.Body;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.mob.SpeciesProfile;
import java.util.List;
import java.util.Map;

/** The troll king: a {@link Giant} of the {@link Giantkin}. */
public final class TrollKing extends Giant implements Giantkin {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "troll-king";

    private static final Map<String, String> COLOURS = colours(
            "body", "#3e5a4e",
            "accent", "#d8b048",
            "detail", "#26403a",
            "outline", "#08120e");

    /** For Jackson and {@link SpeciesList}. */
    TrollKing() {
        super(PROTOTYPE, "troll king");
    }

    @Override
    protected SpeciesProfile profile() {
        return SpeciesProfile.builder()
                .mass(400_000.0)
                .speed(1.05)
                .vision(12.0)
                .radius(0.7)
                .hp(80.0)
                .level(33.0)
                .challenge(0.32)
                .strength(16.0)
                .dexterity(7.0)
                .intelligence(4.0)
                .body(new Body(true))
                .bloodColor(BloodColor.GREEN)
                .naturalDamage(9.5, new DamageTypes(0.6, 0.1, 0.3))
                .naturalReach(0.6)
                .naturalStrikeTime(1.1)
                .naturalProtection(new Protection(8.0, 7.0, 7.0))
                .skill("unarmed", 14.0)
                .skill("clubs", 14.0)
                .skill("dodging", 4.0)
                .skill("throwing", 8.0)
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
        return List.of("roar");
    }
}
