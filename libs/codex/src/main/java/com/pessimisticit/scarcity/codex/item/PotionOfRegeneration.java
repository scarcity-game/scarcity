package com.pessimisticit.scarcity.codex.item;

import com.pessimisticit.scarcity.world.model.Capacity;
import com.pessimisticit.scarcity.world.model.item.Potion;
import com.pessimisticit.scarcity.world.model.rules.Draught;
import java.util.Map;

/** A potion of regeneration: whole within a minute when nothing strikes, far less in a fight, which holds it back. */
public final class PotionOfRegeneration extends Potion {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "potion-of-regeneration";

    private static final Draught DRAUGHT = new Draught.Lasts("regeneration", 60.0, Map.of(Capacity.REGENERATION, 10.0));

    /** Its prototype's values: for Jackson, and its prototype ({@code ItemPrototypes}). */
    public PotionOfRegeneration() {
        super(PROTOTYPE, "potion of regeneration");
    }

    @Override
    public Draught draught() {
        return DRAUGHT;
    }
}
