package com.pessimisticit.scarcity.codex.item;

import com.pessimisticit.scarcity.world.model.Capacity;
import com.pessimisticit.scarcity.world.model.item.Potion;
import com.pessimisticit.scarcity.world.model.rules.Draught;
import java.util.Map;

/** A potion of eagle eyes: sees half as far again. */
public final class PotionOfEagleEyes extends Potion {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "potion-of-eagle-eyes";

    private static final Draught DRAUGHT = new Draught.Lasts("eagle-eyes", 300.0, Map.of(Capacity.VISION, 1.5));

    /** Its prototype's values: for Jackson, and its prototype ({@code ItemPrototypes}). */
    public PotionOfEagleEyes() {
        super(PROTOTYPE, "potion of eagle eyes");
    }

    @Override
    public Draught draught() {
        return DRAUGHT;
    }
}
