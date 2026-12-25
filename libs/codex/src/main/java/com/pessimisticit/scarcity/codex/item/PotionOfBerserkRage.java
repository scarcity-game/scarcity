package com.pessimisticit.scarcity.codex.item;

import com.pessimisticit.scarcity.world.model.Capacity;
import com.pessimisticit.scarcity.world.model.item.Potion;
import com.pessimisticit.scarcity.world.model.rules.Draught;
import java.util.Map;

/** A potion of berserk rage: harder and quicker blows, and no thought of dodging, for one fight. */
public final class PotionOfBerserkRage extends Potion {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "potion-of-berserk-rage";

    private static final Draught DRAUGHT = new Draught.Lasts("berserk-rage", 20.0,
            Map.of(Capacity.DAMAGE, 1.5, Capacity.SPEED, 1.4, Capacity.ATTACK_SPEED, 1.4, Capacity.EVASION, 0.7));

    /** Its prototype's values: for Jackson, and its prototype ({@code ItemPrototypes}). */
    public PotionOfBerserkRage() {
        super(PROTOTYPE, "potion of berserk rage");
    }

    @Override
    public Draught draught() {
        return DRAUGHT;
    }
}
