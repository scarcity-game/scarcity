package com.pessimisticit.scarcity.codex.item;

import com.pessimisticit.scarcity.codex.effect.Effects;
import com.pessimisticit.scarcity.world.model.item.Potion;
import com.pessimisticit.scarcity.world.model.rules.Draught;

/** A potion of dodging: the next blows that would hit its drinker miss. */
public final class PotionOfDodging extends Potion {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "potion-of-dodging";

    private static final int LEVEL = 10;

    private static final Draught DRAUGHT = new Draught.Lasts(Effects.DODGING.at(LEVEL));

    /** Its prototype's values: for Jackson, and its prototype ({@code ItemPrototypes}). */
    public PotionOfDodging() {
        super(PROTOTYPE, "potion of dodging (" + LEVEL + ")");
    }

    @Override
    public Draught draught() {
        return DRAUGHT;
    }
}
