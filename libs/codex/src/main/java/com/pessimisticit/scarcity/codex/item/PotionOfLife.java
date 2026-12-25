package com.pessimisticit.scarcity.codex.item;

import com.pessimisticit.scarcity.world.model.item.Potion;
import com.pessimisticit.scarcity.world.model.rules.Draught;

/** A potion of life: more max hp, for good. */
public final class PotionOfLife extends Potion {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "potion-of-life";

    private static final Draught DRAUGHT = new Draught.GivesMaxHp(0.15);

    /** Its prototype's values: for Jackson, and its prototype ({@code ItemPrototypes}). */
    public PotionOfLife() {
        super(PROTOTYPE, "potion of life");
    }

    @Override
    public Draught draught() {
        return DRAUGHT;
    }
}
