package com.pessimisticit.scarcity.codex.item;

import com.pessimisticit.scarcity.codex.effect.Effects;
import com.pessimisticit.scarcity.world.model.item.Potion;
import com.pessimisticit.scarcity.world.model.rules.Draught;

/** A potion of stone shell: a shell that takes the damage in its drinker's place. */
public final class PotionOfStoneShell extends Potion {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "potion-of-stone-shell";

    private static final int LEVEL = 10;

    private static final Draught DRAUGHT = new Draught.Lasts(Effects.STONE_SHELL.at(LEVEL));

    /** Its prototype's values: for Jackson, and its prototype ({@code ItemPrototypes}). */
    public PotionOfStoneShell() {
        super(PROTOTYPE, "potion of stone shell (" + LEVEL + ")");
    }

    @Override
    public Draught draught() {
        return DRAUGHT;
    }
}
