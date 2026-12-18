package com.pessimisticit.scarcity.world.model.item;

import com.pessimisticit.scarcity.world.model.Item;
import com.pessimisticit.scarcity.world.model.StoredResource;
import java.util.random.RandomGenerator;

/** A thing that is only its mass, such as a pebble or rubble: it can be carried and thrown, never worn. */
@StoredResource
public abstract class Plain extends Item {

    protected Plain(String prototype, String name, Measure measure, double grams) {
        super(prototype, name, measure, grams);
    }

    /** Itself: a plain thing has no values to vary. */
    @Override
    public final Item varied(RandomGenerator rng) {
        return this;
    }
}
