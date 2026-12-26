package com.pessimisticit.scarcity.codex.item;

import com.pessimisticit.scarcity.codex.effect.Effects;
import com.pessimisticit.scarcity.world.model.item.Potion;
import com.pessimisticit.scarcity.world.model.rules.Draught;

/** A potion of berserk rage: stronger and quicker for as long as the fight goes on. */
public final class PotionOfBerserkRage extends Potion {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "potion-of-berserk-rage";

    private static final Draught DRAUGHT = new Draught.Lasts(Effects.BERSERK_RAGE);

    /** Its prototype's values: for Jackson, and its prototype ({@code ItemPrototypes}). */
    public PotionOfBerserkRage() {
        super(PROTOTYPE, "potion of berserk rage");
    }

    @Override
    public Draught draught() {
        return DRAUGHT;
    }
}
