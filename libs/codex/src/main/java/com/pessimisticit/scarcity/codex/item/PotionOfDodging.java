package com.pessimisticit.scarcity.codex.item;

import com.pessimisticit.scarcity.world.model.Capacity;
import com.pessimisticit.scarcity.world.model.item.Potion;
import com.pessimisticit.scarcity.world.model.rules.Draught;
import java.util.Map;

/** A potion of dodging: harder to hit for a fight or two. */
public final class PotionOfDodging extends Potion {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "potion-of-dodging";

    private static final Draught DRAUGHT = new Draught.Lasts("dodging", 60.0, Map.of(Capacity.EVASION, 1.75));

    /** Its prototype's values: for Jackson, and its prototype ({@code ItemPrototypes}). */
    public PotionOfDodging() {
        super(PROTOTYPE, "potion of dodging");
    }

    @Override
    public Draught draught() {
        return DRAUGHT;
    }
}
