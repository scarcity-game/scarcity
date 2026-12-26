package com.pessimisticit.scarcity.codex.item;

import com.pessimisticit.scarcity.world.model.item.Potion;
import com.pessimisticit.scarcity.world.model.rules.Draught;

/** A potion of experience: half a level. */
public final class PotionOfExperience extends Potion {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "potion-of-experience";

    private static final Draught DRAUGHT = new Draught.GivesExperience(0.5);

    /** Its prototype's values: for Jackson, and its prototype ({@code ItemPrototypes}). */
    public PotionOfExperience() {
        super(PROTOTYPE, "potion of experience");
    }

    @Override
    public Draught draught() {
        return DRAUGHT;
    }
}
