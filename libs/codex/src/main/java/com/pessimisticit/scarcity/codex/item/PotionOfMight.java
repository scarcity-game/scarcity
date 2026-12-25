package com.pessimisticit.scarcity.codex.item;

import com.pessimisticit.scarcity.world.model.Capacity;
import com.pessimisticit.scarcity.world.model.item.Potion;
import com.pessimisticit.scarcity.world.model.rules.Draught;
import java.util.Map;

/** A potion of might: harder blows and throws for a fight or two. */
public final class PotionOfMight extends Potion {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "potion-of-might";

    private static final Draught DRAUGHT = new Draught.Lasts("might", 60.0, Map.of(Capacity.DAMAGE, 1.5));

    /** Its prototype's values: for Jackson, and its prototype ({@code ItemPrototypes}). */
    public PotionOfMight() {
        super(PROTOTYPE, "potion of might");
    }

    @Override
    public Draught draught() {
        return DRAUGHT;
    }
}
