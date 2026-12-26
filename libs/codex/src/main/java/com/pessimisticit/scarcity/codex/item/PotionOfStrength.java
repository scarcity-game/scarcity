package com.pessimisticit.scarcity.codex.item;

import com.pessimisticit.scarcity.world.model.item.Potion;
import com.pessimisticit.scarcity.world.model.rules.Draught;

/** A potion of strength: stronger, for good. */
public final class PotionOfStrength extends Potion {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "potion-of-strength";

    private static final Draught DRAUGHT = new Draught.GivesStrength(0.5);

    /** Its prototype's values: for Jackson, and its prototype ({@code ItemPrototypes}). */
    public PotionOfStrength() {
        super(PROTOTYPE, "potion of strength");
    }

    @Override
    public Draught draught() {
        return DRAUGHT;
    }
}
