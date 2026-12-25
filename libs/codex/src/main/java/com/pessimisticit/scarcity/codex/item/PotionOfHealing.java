package com.pessimisticit.scarcity.codex.item;

import com.pessimisticit.scarcity.world.model.item.Potion;
import com.pessimisticit.scarcity.world.model.rules.Draught;

/** A potion of healing: most of its drinker's hp back at once. */
public final class PotionOfHealing extends Potion {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "potion-of-healing";

    private static final Draught DRAUGHT = new Draught.Heals(0.75);

    /** Its prototype's values: for Jackson, and its prototype ({@code ItemPrototypes}). */
    public PotionOfHealing() {
        super(PROTOTYPE, "potion of healing");
    }

    @Override
    public Draught draught() {
        return DRAUGHT;
    }
}
