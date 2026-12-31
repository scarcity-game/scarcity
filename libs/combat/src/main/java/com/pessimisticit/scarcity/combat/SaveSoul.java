package com.pessimisticit.scarcity.combat;

import com.pessimisticit.scarcity.world.model.Uses;

/** {@code save-soul}: damage that would leave the wearer at 0 hp or less does nothing at all. */
final class SaveSoul implements Answer {

    static final String NAME = "save-soul";

    @Override
    public String name() {
        return NAME;
    }

    @Override
    public Uses.Use use() {
        return Uses.Use.SAVE_SOUL;
    }

    @Override
    public boolean negates(double hpAfter) {
        return hpAfter <= 0.0;
    }
}
