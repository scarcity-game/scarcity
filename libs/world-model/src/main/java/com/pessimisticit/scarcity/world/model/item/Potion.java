package com.pessimisticit.scarcity.world.model.item;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonSetter;
import com.pessimisticit.scarcity.world.model.Item;
import com.pessimisticit.scarcity.world.model.StoredResource;
import com.pessimisticit.scarcity.world.model.rules.Draught;
import com.pessimisticit.scarcity.world.model.rules.DrinkAction;
import java.util.List;
import java.util.random.RandomGenerator;
import tools.jackson.databind.JsonNode;

/**
 * A drink that does something to whoever drinks it (docs/items.md, "Potions"): what, its class says as a
 * {@link Draught}. Counted, so like potions stack. It lets the creature that carries it {@code drink}.
 */
@StoredResource
public abstract class Potion extends Item {

    /** The grams of one: a small flask. */
    private static final double GRAMS = 200.0;

    /** One of it, called {@code name}. */
    protected Potion(String prototype, String name) {
        super(prototype, name, Measure.COUNT, GRAMS);
    }

    /** What drinking one does. Derived from the class: written for a client, dropped on read. */
    @JsonProperty("draught")
    public abstract Draught draught();

    /** Read and dropped: {@link #draught} is the class's. */
    @JsonSetter("draught")
    @SuppressWarnings("unused")
    private void writtenDraught(JsonNode ignored) {
        // Derived again from the class.
    }

    @Override
    public final List<String> offered() {
        return List.of(DrinkAction.NAME);
    }

    /** Itself: every potion of a kind does the same. */
    @Override
    public final Item varied(RandomGenerator rng) {
        return this;
    }
}
