package com.pessimisticit.scarcity.world.intelligence;

import com.pessimisticit.scarcity.world.db.AreaMemories;
import com.pessimisticit.scarcity.world.engine.AreaSnapshot;
import com.pessimisticit.scarcity.world.model.Cell;
import com.pessimisticit.scarcity.world.model.Creature;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Faction;
import com.pessimisticit.scarcity.world.model.Factions;
import com.pessimisticit.scarcity.world.model.Memory;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.Shape;
import com.pessimisticit.scarcity.world.model.Stairs;
import com.pessimisticit.scarcity.world.model.TurnRequest;
import com.pessimisticit.scarcity.world.model.rules.AreaView;
import com.pessimisticit.scarcity.world.model.rules.Sight;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * What an intelligence service is told of a turn (docs/actions.md, "Intelligence services"): the
 * entity, the cells within range of it that it sees or has seen (and any wall between it and one it perceives), the walls of those cells, the other
 * entities in range that it perceives ({@link Sight}), and the faction relations of the area's game. Entities others may
 * stand on or over ({@code overlap}: blood, corpses, stashes, dens) are sent only to a service
 * registered with {@code overlapping} (#592): an area's marks pile up into hundreds, and no service
 * that plays fighters looks at them. Stairs it perceives are sent to all: a mob may follow someone by them.
 */
final class TurnContexts {

    /** The version an entity the advance made is sent with: the first one it is written at. */
    static final long FIRST_VERSION = 1L;

    private TurnContexts() {
    }

    /**
     * The request for {@code entity}'s turn since {@code since} in {@code snapshot}, an area as committed.
     *
     * @param areaMemories what the area's mobs remembered before this turn; the request has the entity's with this
     *     turn's look round
     * @return empty when the entity isn't in the area any more: the turn is stale
     */
    static Optional<TurnRequest> of(AreaSnapshot snapshot, String entity, double since,
            IntelligenceProperties.Service service, AreaMemories areaMemories) {
        return of(snapshot.area().id(), snapshot.entities(), snapshot.cells().values(), entity,
                new Reach(since, service, snapshot.factions(), areaMemories, snapshot.area().passage()));
    }

    /**
     * The request for {@code entity}'s turn in {@code areaView}, the area as an advance has it now
     * (a turn decided inside the advance): its entities' versions are as loaded. An entity the
     * advance made (a den's new mob, fresh blood, a thrown stone's stash) isn't stored yet: it is
     * sent with its id and {@link #FIRST_VERSION}, so a mob made in the advance takes its turns in it
     * and the others see it. The version is never checked here: the answer starts inside the advance.
     */
    static Optional<TurnRequest> of(AreaView areaView, String entity, double since,
            IntelligenceProperties.Service service, AreaMemories areaMemories) {
        List<Entity> all = areaView.entities().entrySet().stream()
                .map(entry -> asSent(entry.getKey(), entry.getValue()))
                .toList();
        return of(areaView.areaId(), all, areaView.cells().values(), entity,
                new Reach(since, service, areaView.factions(), areaMemories, areaView.area().passage()));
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
        List<Cell> inRange = allCells.stream().filter(cell -> cell.distanceTo(at) <= range).toList();
        Sight sight = new Sight(self, self.vision() == null ? range : Math.min(range, self.vision()), opaque(inRange, all));
        List<Entity> perceived = all.stream()
                .filter(candidate -> !candidate.id().equals(entity) && reach.sends(candidate)
                        && isPerceived(candidate, sight, range))
                .toList();
        List<Cell> cells = inRange.stream()
                .filter(cell -> reach.areaMemories().knows(entity, cell.id()) || sight.perceives(cell)
                        || cell.kind() == Cell.Kind.WALL
                                && perceived.stream().anyMatch(other -> sight.between(cell, other)))
                .toList();
        Set<String> cellIds = cells.stream().map(Cell::id).collect(Collectors.toSet());
        List<Entity> entities = Stream.concat(perceived.stream(),
                all.stream().filter(wall -> wall.cell() != null && cellIds.contains(wall.cell()))).toList();
        return Optional.of(TurnRequest.builder().area(areaId).entity(entity).version(self.version())
                .since(reach.since()).range(range).self(self).entities(entities).cells(cells)
                .factions(reach.factions()).memory(reach.remembered(self, entities, sight))
                .passage(reach.passage()).build());
    }

    /**
     * The turn's own parts: since when, the service (how far it sees, and what), the game's factions, the mobs'
     * memories, and the area's passage.
     */
    private record Reach(double since, IntelligenceProperties.Service service, Map<String, Faction> factions,
            AreaMemories areaMemories, Double passage) {

        /** Whether the service is sent {@code entity} at all, perceived or not: an overlapping one but stairs only if it asks. */
        boolean sends(Entity entity) {
            return service.overlapping() || !entity.overlap() || entity instanceof Stairs;
        }

        /** What {@code self} remembers once it has looked round: the creatures it is hostile to among {@code entities}. */
        Memory remembered(Entity self, List<Entity> entities, Sight sight) {
            List<Entity> seen = entities.stream().filter(entity -> entity instanceof Creature && entity.damageable()
                    && Factions.hostile(factions, self, entity)).toList();
            return sight.remembered(areaMemories.of(self.id()), seen, since);
        }
    }

    /** What can't be seen through: the wall cells in range, and the walls with no cell. */
    private static List<Shape.Polygon> opaque(List<Cell> cells, Collection<Entity> all) {
        Stream<List<Position>> ofCells = cells.stream().filter(cell -> cell.kind() == Cell.Kind.WALL).map(Cell::polygon);
        Stream<List<Position>> bare = all.stream()
                .filter(entity -> entity.cell() == null && entity.polygon() != null && !entity.overlap())
                .map(Entity::polygon);
        return Stream.concat(ofCells, bare).map(Shape.Polygon::new).toList();
    }

    /**
     * Whether the entity whose turn it is perceives {@code other}, which has no cell: a wall that has one goes with it. A
     * wall with none is sent whenever its position is in range: it hides what is behind it, never itself.
     */
    private static boolean isPerceived(Entity other, Sight sight, double range) {
        if (other.cell() != null || other.position() == null) {
            return false;
        }
        return other.polygon() == null ? sight.perceives(other)
                : other.position().distanceTo(sight.viewer().position()) <= range;
    }
}
