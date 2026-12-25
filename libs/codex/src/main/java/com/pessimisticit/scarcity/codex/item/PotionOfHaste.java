package com.pessimisticit.scarcity.codex.item;

import com.pessimisticit.scarcity.world.model.Capacity;
import com.pessimisticit.scarcity.world.model.item.Potion;
import com.pessimisticit.scarcity.world.model.rules.Draught;
import java.util.Map;

/** A potion of haste: quicker on its feet and with its weapon. */
public final class PotionOfHaste extends Potion {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "potion-of-haste";

    private static final Draught DRAUGHT = new Draught.Lasts("haste", 40.0,
            Map.of(Capacity.SPEED, 1.5, Capacity.ATTACK_SPEED, 1.5));

    /** Its prototype's values: for Jackson, and its prototype ({@code ItemPrototypes}). */
    public PotionOfHaste() {
        super(PROTOTYPE, "potion of haste");
    }

    @Override
    public Draught draught() {
        return DRAUGHT;
    }
}
