package com.pessimisticit.scarcity.predator;

import com.pessimisticit.scarcity.controller.Choice.Situation;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.mob.Species;
import java.util.List;

/** The others of its species that a beast which hunts in a pack ({@link Species#packs}) is told of. */
record Pack(List<Entity> mates) {

    Pack(Situation turn) {
        this(!(turn.entity() instanceof Species species && species.packs()) ? List.of()
                : turn.areaView().entities().values().stream()
                        .filter(entity -> !entity.id().equals(turn.entity().id())
                                && entity.getClass() == turn.entity().getClass())
                        .toList());
    }

    /** Whether one of them is farther than {@code distance} metres from {@code quarry}: it is worth waiting for. */
    boolean straggles(Entity quarry, double distance) {
        return mates.stream().anyMatch(mate -> mate.position().distanceTo(quarry.position()) > distance);
    }
}
