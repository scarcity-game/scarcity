package com.pessimisticit.scarcity.codex.item;

import com.pessimisticit.scarcity.world.model.Capacity;
import com.pessimisticit.scarcity.world.model.item.Potion;
import com.pessimisticit.scarcity.world.model.rules.Draught;
import java.util.Map;

/** A potion of stoneskin: about a suit of mail more of armour. */
public final class PotionOfStoneskin extends Potion {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "potion-of-stoneskin";

    private static final Draught DRAUGHT = new Draught.Lasts("stoneskin", 60.0, Map.of(Capacity.PROTECTION, 6.0));

    /** Its prototype's values: for Jackson, and its prototype ({@code ItemPrototypes}). */
    public PotionOfStoneskin() {
        super(PROTOTYPE, "potion of stoneskin");
    }

    @Override
    public Draught draught() {
        return DRAUGHT;
    }
}
