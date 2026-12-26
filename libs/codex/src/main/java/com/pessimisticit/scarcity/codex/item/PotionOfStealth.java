package com.pessimisticit.scarcity.codex.item;

import com.pessimisticit.scarcity.codex.effect.Effects;
import com.pessimisticit.scarcity.world.model.item.Potion;
import com.pessimisticit.scarcity.world.model.rules.Draught;

/** A potion of stealth: steps heard from a third as far, long enough to cross a level. */
public final class PotionOfStealth extends Potion {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "potion-of-stealth";

    private static final Draught DRAUGHT = new Draught.Lasts(Effects.STEALTH);

    /** Its prototype's values: for Jackson, and its prototype ({@code ItemPrototypes}). */
    public PotionOfStealth() {
        super(PROTOTYPE, "potion of stealth");
    }

    @Override
    public Draught draught() {
        return DRAUGHT;
    }
}
