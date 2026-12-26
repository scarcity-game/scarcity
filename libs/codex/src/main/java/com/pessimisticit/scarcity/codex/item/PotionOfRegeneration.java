package com.pessimisticit.scarcity.codex.item;

import com.pessimisticit.scarcity.codex.effect.Effects;
import com.pessimisticit.scarcity.world.model.item.Potion;
import com.pessimisticit.scarcity.world.model.rules.Draught;

/** A potion of regeneration: hp back each second until its drinker is whole, blows or not. */
public final class PotionOfRegeneration extends Potion {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "potion-of-regeneration";

    private static final int LEVEL = 1;

    private static final Draught DRAUGHT = new Draught.Lasts(Effects.REGENERATION.at(LEVEL));

    /** Its prototype's values: for Jackson, and its prototype ({@code ItemPrototypes}). */
    public PotionOfRegeneration() {
        super(PROTOTYPE, "potion of regeneration (" + LEVEL + ")");
    }

    @Override
    public Draught draught() {
        return DRAUGHT;
    }
}
