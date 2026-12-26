package com.pessimisticit.scarcity.codex.item;

import com.pessimisticit.scarcity.codex.effect.Effects;
import com.pessimisticit.scarcity.world.model.Amount;
import com.pessimisticit.scarcity.world.model.item.Potion;
import com.pessimisticit.scarcity.world.model.rules.Draught;

/** A potion of healing: hp back at once, 5 or 10% of max hp a level, and a little more after. */
public final class PotionOfHealing extends Potion {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "potion-of-healing";

    private static final int LEVEL = 2;

    private static final Draught DRAUGHT = new Draught.Heals(new Amount(5.0 * LEVEL, 0.1 * LEVEL),
            Effects.AFTER_HEALING);

    /** Its prototype's values: for Jackson, and its prototype ({@code ItemPrototypes}). */
    public PotionOfHealing() {
        super(PROTOTYPE, "potion of healing (" + LEVEL + ")");
    }

    @Override
    public Draught draught() {
        return DRAUGHT;
    }
}
