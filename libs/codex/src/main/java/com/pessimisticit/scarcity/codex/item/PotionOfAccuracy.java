package com.pessimisticit.scarcity.codex.item;

import com.pessimisticit.scarcity.codex.effect.Effects;
import com.pessimisticit.scarcity.world.model.item.Potion;
import com.pessimisticit.scarcity.world.model.rules.Draught;

/** A potion of accuracy: better aim until enough attacks have landed. */
public final class PotionOfAccuracy extends Potion {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "potion-of-accuracy";

    private static final int LEVEL = 5;

    private static final Draught DRAUGHT = new Draught.Lasts(Effects.ACCURACY.at(LEVEL));

    /** Its prototype's values: for Jackson, and its prototype ({@code ItemPrototypes}). */
    public PotionOfAccuracy() {
        super(PROTOTYPE, "potion of accuracy (" + LEVEL + ")");
    }

    @Override
    public Draught draught() {
        return DRAUGHT;
    }
}
