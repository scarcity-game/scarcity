package com.pessimisticit.scarcity.codex.item;

import com.pessimisticit.scarcity.world.model.Capacity;
import com.pessimisticit.scarcity.world.model.item.Potion;
import com.pessimisticit.scarcity.world.model.rules.Draught;
import java.util.Map;

/** A potion of accuracy: surer blows and throws for a fight or two. */
public final class PotionOfAccuracy extends Potion {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "potion-of-accuracy";

    private static final Draught DRAUGHT = new Draught.Lasts("accuracy", 60.0, Map.of(Capacity.ACCURACY, 2.0));

    /** Its prototype's values: for Jackson, and its prototype ({@code ItemPrototypes}). */
    public PotionOfAccuracy() {
        super(PROTOTYPE, "potion of accuracy");
    }

    @Override
    public Draught draught() {
        return DRAUGHT;
    }
}
