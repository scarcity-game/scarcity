package com.pessimisticit.scarcity.codex.item;

import com.pessimisticit.scarcity.codex.effect.Effects;
import com.pessimisticit.scarcity.world.model.item.Potion;
import com.pessimisticit.scarcity.world.model.rules.Draught;

/** A potion of cleaving: its drinker's next strikes hit every enemy in reach. */
public final class PotionOfCleaving extends Potion {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "potion-of-cleaving";

    private static final int LEVEL = 3;

    private static final Draught DRAUGHT = new Draught.Lasts(Effects.CLEAVING.at(LEVEL));

    /** Its prototype's values: for Jackson, and its prototype ({@code ItemPrototypes}). */
    public PotionOfCleaving() {
        super(PROTOTYPE, "potion of cleaving (" + LEVEL + ")");
    }

    @Override
    public Draught draught() {
        return DRAUGHT;
    }
}
