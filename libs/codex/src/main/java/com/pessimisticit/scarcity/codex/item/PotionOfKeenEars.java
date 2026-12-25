package com.pessimisticit.scarcity.codex.item;

import com.pessimisticit.scarcity.world.model.Capacity;
import com.pessimisticit.scarcity.world.model.item.Potion;
import com.pessimisticit.scarcity.world.model.rules.Draught;
import java.util.Map;

/** A potion of keen ears: hears from three times as far. */
public final class PotionOfKeenEars extends Potion {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "potion-of-keen-ears";

    private static final Draught DRAUGHT = new Draught.Lasts("keen-ears", 300.0, Map.of(Capacity.HEARING, 9.0));

    /** Its prototype's values: for Jackson, and its prototype ({@code ItemPrototypes}). */
    public PotionOfKeenEars() {
        super(PROTOTYPE, "potion of keen ears");
    }

    @Override
    public Draught draught() {
        return DRAUGHT;
    }
}
