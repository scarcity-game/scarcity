package com.pessimisticit.scarcity.codex.item;

import com.pessimisticit.scarcity.codex.effect.Effects;
import com.pessimisticit.scarcity.world.model.item.Potion;
import com.pessimisticit.scarcity.world.model.rules.Draught;

/** A potion of haste: everything its drinker does takes less than half the time. */
public final class PotionOfHaste extends Potion {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "potion-of-haste";

    private static final Draught DRAUGHT = new Draught.Lasts(Effects.HASTE);

    /** Its prototype's values: for Jackson, and its prototype ({@code ItemPrototypes}). */
    public PotionOfHaste() {
        super(PROTOTYPE, "potion of haste");
    }

    @Override
    public Draught draught() {
        return DRAUGHT;
    }
}
