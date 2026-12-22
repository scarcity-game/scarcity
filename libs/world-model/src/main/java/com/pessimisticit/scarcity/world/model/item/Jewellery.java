package com.pessimisticit.scarcity.world.model.item;

import com.pessimisticit.scarcity.world.model.Item;
import com.pessimisticit.scarcity.world.model.Quality;
import com.pessimisticit.scarcity.world.model.Slot;
import java.util.List;
import java.util.random.RandomGenerator;

/** A piece worn for itself, at the neck, the wrist or on a finger: no values to vary, no quality. */
public abstract class Jewellery extends Equippable {

    protected Jewellery(String prototype, String name, double grams, Slot slot) {
        super(prototype, name, grams, List.of(slot));
    }

    /** Itself: a piece of jewellery has no values to vary. */
    @Override
    public final Item varied(RandomGenerator rng) {
        return this;
    }

    @Override
    public final boolean takesQuality() {
        return false;
    }

    /** Never: jewellery is made with no quality. */
    @Override
    protected final void scale(Quality factors) {
        throw new IllegalArgumentException("quality: a " + prototype() + " is made with none");
    }
}
