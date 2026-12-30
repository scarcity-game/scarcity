package com.pessimisticit.scarcity.world.intelligence;

import com.pessimisticit.scarcity.world.db.AreaMemories;
import com.pessimisticit.scarcity.world.engine.AreaSnapshot;
import com.pessimisticit.scarcity.world.model.Cell;
import com.pessimisticit.scarcity.world.model.Creature;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Factions;
import com.pessimisticit.scarcity.world.model.Item;
import com.pessimisticit.scarcity.world.model.Memory;
import com.pessimisticit.scarcity.world.model.Resource;
import com.pessimisticit.scarcity.world.model.Stairs;
import com.pessimisticit.scarcity.world.model.Stash;
import com.pessimisticit.scarcity.world.model.TurnRequest;
import com.pessimisticit.scarcity.world.model.rules.AreaView;
import com.pessimisticit.scarcity.world.model.rules.LookRound;
import com.pessimisticit.scarcity.world.model.rules.Sight;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * What an intelligence service is told of a turn (docs/actions.md, "Intelligence services"): the entity and what it
 * carries, the cells within range of it that it sees or has seen (and any wall between it and one it perceives), the
 * walls of those cells, the other entities in range that it perceives ({@link LookRound}), and the faction relations
 * of the area's game. Entities others may stand on or over ({@code overlap}: blood, corpses, stashes, dens) are sent
 * only to a service registered with {@code overlapping} (#592): an area's marks pile up into hundreds, and no service
 * that plays fighters looks at them. Stairs it perceives are sent to all, as a mob may follow someone by them, and a
 * stash with a prize in it, which mobs go for.
 *
 * @param service whose turn it is: how far it sees, and what it is sent
 * @param areaMemories what the area's mobs remembered before this turn; a request has its entity's with this turn's
 *     look round
 */
record TurnContexts(IntelligenceProperties.Service service, AreaMemories areaMemories) {

    /** The version an entity the advance made is sent with: the first one it is written at. */
    static final long FIRST_VERSION = 1L;

    /**
     * The request for {@code entity}'s turn since {@code since} in {@code snapshot}, an area as committed.
     *
     * @return empty when the entity isn't in the area any more: the turn is stale
     */
    Optional<TurnRequest> of(AreaSnapshot snapshot, String entity, double since) {
        return of(snapshot.area().id(), snapshot.entities(), snapshot.cells().values(), entity,
                new Reach(since, snapshot.area().time(), snapshot.factions(), snapshot.area().passage(),
                        snapshot.items().getOrDefault(entity, List.of())));
    }

    /**
     * The request for {@code entity}'s turn in {@code areaView}, the area as an advance has it now
     * (a turn decided inside the advance): its entities' versions are as loaded. An entity the
     * advance made (a den's new mob, fresh blood, a thrown stone's stash) isn't stored yet: it is
     * sent with its id and {@link #FIRST_VERSION}, so a mob made in the advance takes its turns in it
     * and the others see it. The version is never checked here: the answer starts inside the advance.
     */
    Optional<TurnRequest> of(AreaView areaView, String entity, double since) {
        List<Entity> all = areaView.entities().entrySet().stream()
                .map(entry -> asSent(entry.getKey(), entry.getValue()))
                .toList();
        return of(areaView.areaId(), all, areaView.cells().values(), entity,
                new Reach(since, areaView.time(), areaView.factions(), areaView.area().passage(),
                        areaView.itemsIn(entity).stream().map(id -> asSent(id, areaView.peekItem(id))).toList()));
    }

    private static <T extends Resource> T asSent(String id, T resource) {
        if (resource.stored()) {
            return resource;
        }
        T withId = resource.id() == null ? resource.withId(id) : resource;
        return withId.withVersion(FIRST_VERSION);
    }

    private Optional<TurnRequest> of(String areaId, Collection<Entity> all, Collection<Cell> allCells,
            String entity, Reach reach) {
        double range = service.range();
        Optional<Entity> found = all.stream().filter(candidate -> candidate.id().equals(entity)).findFirst();
        if (found.isEmpty()) {
            return Optional.empty();
        }
        Entity self = found.get();
        LookRound look = new LookRound(self, range, reach.time(), all, allCells);
        List<Entity> perceived = all.stream()
                .filter(candidate -> !candidate.id().equals(entity) && sends(candidate) && look.perceives(candidate))
                .toList();
        List<Cell> cells = look.inRange().stream()
                .filter(cell -> areaMemories.knows(entity, cell.id()) || look.perceives(cell, perceived))
                .toList();
        Set<String> cellIds = cells.stream().map(Cell::id).collect(Collectors.toSet());
        List<Entity> entities = Stream.concat(perceived.stream(),
                all.stream().filter(wall -> wall.cell() != null && cellIds.contains(wall.cell()))).toList();
        return Optional.of(TurnRequest.builder().area(areaId).entity(entity).version(self.version())
                .since(reach.since()).range(range).self(self).items(reach.carried()).entities(entities).cells(cells)
                .factions(reach.factions())
                .memory(reach.remembered(self, entities, look.sight(), areaMemories.of(self.id())))
                .passage(reach.passage()).build());
    }

    /**
     * Whether the service is sent {@code entity} at all, perceived or not: an overlapping one only if it asks, but for
     * stairs and a stash with a prize in it.
     */
    private boolean sends(Entity entity) {
        boolean prized = entity instanceof Stash stash && stash.prize() != null;
        return service.overlapping() || !entity.overlap() || entity instanceof Stairs || prized;
    }

    /** The turn's own parts: since when, the game time now, the game's factions, the area's passage, and its items. */
    private record Reach(double since, double time, Factions factions, Double passage, List<Item> carried) {

        /**
         * What {@code self} remembers once it has looked round: the creatures it is hostile to among {@code entities}.
         */
        Memory remembered(Entity self, List<Entity> entities, Sight sight, Memory before) {
            List<Entity> seen = entities.stream().filter(entity -> entity instanceof Creature && entity.damageable()
                    && factions.hostile(self, entity)).toList();
            return sight.remembered(before, seen, since);
        }
    }
}
