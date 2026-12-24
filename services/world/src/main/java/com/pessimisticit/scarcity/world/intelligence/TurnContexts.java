package com.pessimisticit.scarcity.world.intelligence;

import com.pessimisticit.scarcity.world.engine.AreaSnapshot;
import com.pessimisticit.scarcity.world.model.Cell;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Faction;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.Stairs;
import com.pessimisticit.scarcity.world.model.TurnRequest;
import com.pessimisticit.scarcity.world.model.rules.AreaView;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;

/**
 * What an intelligence service is told of a turn (docs/actions.md, "Intelligence services"): the
 * entity, the cells whose polygon comes within range of it, the entities whose position is within
 * range, the walls of those cells, and the faction relations of the area's game. Entities others may
 * stand on or over ({@code overlap}: blood, corpses, stashes, dens) are sent only to a service
 * registered with {@code overlapping} (#592): an area's marks pile up into hundreds, and no service
 * that plays fighters looks at them. Stairs are always sent: a mob may follow someone by them.
 */
final class TurnContexts {

    /** The version an entity the advance made is sent with: the first one it is written at. */
    static final long FIRST_VERSION = 1L;

    private TurnContexts() {
    }

    /**
     * The request for {@code entity}'s turn since {@code since} in {@code snapshot}, an area as committed.
     *
     * @return empty when the entity isn't in the area any more: the turn is stale
     */
    static Optional<TurnRequest> of(AreaSnapshot snapshot, String entity, double since,
            IntelligenceProperties.Service service) {
        return of(snapshot.area().id(), snapshot.entities(), snapshot.cells().values(), entity,
                new Reach(since, service, snapshot.factions(), snapshot.area().passage()));
    }

    /**
     * The request for {@code entity}'s turn in {@code areaView}, the area as an advance has it now
     * (a turn decided inside the advance): its entities' versions are as loaded. An entity the
     * advance made (a den's new mob, fresh blood, a thrown stone's stash) isn't stored yet: it is
     * sent with its id and {@link #FIRST_VERSION}, so a mob made in the advance takes its turns in it
     * and the others see it. The version is never checked here: the answer starts inside the advance.
     */
    static Optional<TurnRequest> of(AreaView areaView, String entity, double since,
            IntelligenceProperties.Service service) {
        List<Entity> all = areaView.entities().entrySet().stream()
                .map(entry -> asSent(entry.getKey(), entry.getValue()))
                .toList();
        return of(areaView.areaId(), all, areaView.cells().values(), entity,
                new Reach(since, service, areaView.factions(), areaView.area().passage()));
    }

    private static Entity asSent(String id, Entity entity) {
        if (entity.stored()) {
            return entity;
        }
        Entity withId = entity.id() == null ? entity.withId(id) : entity;
        return withId.withVersion(FIRST_VERSION);
    }

    private static Optional<TurnRequest> of(String areaId, Collection<Entity> all, Collection<Cell> allCells,
            String entity, Reach reach) {
        double range = reach.service().range();
        Optional<Entity> found = all.stream().filter(candidate -> candidate.id().equals(entity)).findFirst();
        if (found.isEmpty()) {
            return Optional.empty();
        }
        Entity self = found.get();
        Position at = self.position();
        List<Cell> cells = new ArrayList<>();
        Set<String> cellIds = new TreeSet<>();
        for (Cell cell : allCells) {
            if (cell.distanceTo(at) <= range) {
                cells.add(cell);
                cellIds.add(cell.id());
            }
        }
        List<Entity> entities = new ArrayList<>();
        for (Entity candidate : all) {
            if (!candidate.id().equals(entity) && reach.sends(candidate) && inRange(candidate, at, range, cellIds)) {
                entities.add(candidate);
            }
        }
        return Optional.of(new TurnRequest(areaId, entity, self.version(), reach.since(), range, self, entities, cells,
                reach.factions(), reach.passage()));
    }

    /**
     * The turn's own parts: since when, the service (how far it sees, and what), the game's factions, and the area's
     * passage.
     */
    private record Reach(double since, IntelligenceProperties.Service service, Map<String, Faction> factions,
            Double passage) {

        /** Whether the service is sent {@code entity} at all, in range or not: an overlapping one but stairs only if it asks. */
        boolean sends(Entity entity) {
            return service.overlapping() || !entity.overlap() || entity instanceof Stairs;
        }
    }

    private static boolean inRange(Entity entity, Position at, double range, Set<String> cellIds) {
        if (entity.cell() != null) {
            return cellIds.contains(entity.cell());
        }
        return entity.position() != null && entity.position().distanceTo(at) <= range;
    }
}
