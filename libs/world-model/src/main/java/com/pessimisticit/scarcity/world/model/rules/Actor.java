package com.pessimisticit.scarcity.world.model.rules;

import com.pessimisticit.scarcity.world.model.Capacity;
import com.pessimisticit.scarcity.world.model.Creature;
import com.pessimisticit.scarcity.world.model.Entity;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/** The entity an action runs on: its id, its state and the area around it. */
public record Actor(String id, Entity entity, AreaView areaView) {

    public Actor {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(entity, "state");
        Objects.requireNonNull(areaView, "area");
    }

    /**
     * The other entities it sees, each with its id, which one made in an advance under way hasn't on it: not those that
     * the view only remembers.
     */
    public List<Entity> seen() {
        return areaView.entities().entrySet().stream()
                .filter(other -> !other.getValue().remembered() && !other.getKey().equals(id))
                .map(other -> other.getValue().id() == null ? other.getValue().<Entity>withId(other.getKey())
                        : other.getValue()).toList();
    }

    /**
     * The names of the actions it can take, each once: its own, for a creature those its worn items offer
     * ({@link Creature#availableActions}), and those of what it carries ({@code Item.offered}).
     */
    public List<String> availableActions() {
        Set<String> available = new LinkedHashSet<>(entity instanceof Creature creature
                ? creature.availableActions() : entity.actions());
        areaView.itemsIn(id).forEach(item -> available.addAll(areaView.peekItem(item).offered()));
        return List.copyOf(available);
    }

    /** How much quicker than usual it does things now ({@link Capacity#SPEED}). */
    public double quickness() {
        return entity.changed(Capacity.SPEED, 1.0, areaView.time());
    }
}
