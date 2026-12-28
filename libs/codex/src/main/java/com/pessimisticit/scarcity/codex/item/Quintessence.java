package com.pessimisticit.scarcity.codex.item;

import com.pessimisticit.scarcity.world.model.item.Prize;

/** The quintessence of scarcity: a {@link Prize}, at the bottom of the main dungeon. */
public final class Quintessence extends Prize {

    /** Its prototype's name. */
    public static final String PROTOTYPE = "quintessence-of-scarcity";

    /** Its prototype's values: for Jackson, and its prototype ({@code ItemPrototypes}). */
    public Quintessence() {
        super(PROTOTYPE, "quintessence of scarcity", 444.0);
    }

    @Override
    public double might() {
        return 4.0;
    }
}
