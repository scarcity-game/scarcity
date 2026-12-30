package com.pessimisticit.scarcity.world.play;

import com.pessimisticit.scarcity.observability.Spans;
import com.pessimisticit.scarcity.resourcemodel.ResourceStore;
import com.pessimisticit.scarcity.world.areas.AreaMaker;
import com.pessimisticit.scarcity.world.engine.AdvanceResult;
import com.pessimisticit.scarcity.world.model.Area;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Game;
import com.pessimisticit.scarcity.world.model.Resource;
import com.pessimisticit.scarcity.world.model.ResourceKind;
import com.pessimisticit.scarcity.world.model.Stairs;
import com.pessimisticit.scarcity.world.model.rules.Departure;
import com.pessimisticit.scarcity.world.seed.FilledStash;
import com.pessimisticit.scarcity.world.seed.GeneratedAreas;
import com.pessimisticit.scarcity.world.seed.GeneratedAreas.GeneratedArea;
import com.pessimisticit.scarcity.world.seed.Inhabitant;
import java.util.ArrayList;
import java.util.List;
import java.util.random.RandomGenerator;
import org.springframework.stereotype.Component;

/**
 * What a crossing writes outside an advance (docs/actions.md, "Crossing areas"): the area made on a first crossing and
 * the arriving entity's placeholder, their ids drawn from the service's random source.
 */
@Component
class ArrivalStore {

    private final ResourceStore resourceStore;
    private final RandomGenerator rng;
    private final AreaMaker areaMaker;
    private final Milestones milestones;
    private final Spans spans;

    ArrivalStore(ResourceStore resourceStore, RandomGenerator rng, AreaMaker areaMaker,
            Milestones milestones, Spans spans) {
        this.resourceStore = resourceStore;
        this.rng = rng;
        this.areaMaker = areaMaker;
        this.milestones = milestones;
        this.spans = spans;
    }

    /**
     * Makes and stores the area below {@code fromArea}, generated (#172, #311, {@link GeneratedAreas}): a stairs up for
     * each stairs that leads there, stairs down, mobs with their gear, walls, and the finds on its floor. A
     * {@code world.crossing.make} span.
     */
    GeneratedArea make(String fromArea, AdvanceResult result, Departure departure) {
        return spans.in("world.crossing.make", () -> store(fromArea, result, departure));
    }

    private GeneratedArea store(String fromArea, AdvanceResult result, Departure departure) {
        String game = resourceStore.parentOf(fromArea)
                .orElseThrow(() -> new IllegalStateException(fromArea + " is not in a game"));
        String toArea = departure.toArea();
        List<Stairs> leading = result.writes().stream()
                .filter(write -> write.resource() instanceof Stairs stairs && toArea.equals(stairs.toArea()))
                .map(write -> (Stairs) write.entity()).toList();
        GeneratedArea generated = areaMaker.make(below(result.area(), leading.getFirst()), leading.size(),
                resourceStore.get(game).map(Game.class::cast).map(Game::seed).orElse(null));
        milestones.reached(game, generated, departure.time());
        resourceStore.create(generated.area().withId(toArea), game);
        List<Resource> children = new ArrayList<>();
        for (int i = 0; i < leading.size(); i++) {
            children.add(generated.stairsUp().get(i).withTo(leading.get(i).id(), fromArea)
                    .withLeadsTo(result.area().name()).withId(leading.get(i).to()));
        }
        generated.stairsDown().forEach(down -> children.add(down.withId(ResourceKind.ENTITY.newId(rng))));
        List<Inhabitant> mobs = generated.mobs().stream()
                .map(mob -> mob.withId(ResourceKind.ENTITY.newId(rng))).toList();
        mobs.forEach(mob -> children.add(mob.creature()));
        for (Entity wall : generated.walls()) {
            children.add(wall.withId(ResourceKind.ENTITY.newId(rng)));
        }
        children.addAll(generated.cells());
        List<FilledStash> finds = generated.finds().stream()
                .map(find -> find.withId(ResourceKind.ENTITY.newId(rng)))
                .toList();
        finds.forEach(find -> children.add(find.stash()));
        generated.scenery().forEach(piece -> children.add(piece.withId(ResourceKind.ENTITY.newId(rng))));
        resourceStore.applyChildren(toArea, children, List.of(), null);
        mobs.forEach(mob -> mob.storeItems(resourceStore));
        finds.forEach(find -> find.storeItems(resourceStore));
        return generated;
    }

    /** Where {@code stairs} of {@code area} lead down to. */
    private static AreaMaker.Place below(Area area, Stairs stairs) {
        return new AreaMaker.Place(stairs.branch() == null ? area.branch() : stairs.branch(), area.depth() + 1);
    }

    /** Puts {@code placeholder} in {@code toArea}, under a new id. */
    void place(Entity placeholder, String toArea) {
        resourceStore.create(placeholder.withId(ResourceKind.ENTITY.newId(rng)), toArea);
    }

    /** Begins the log of {@code areaId}, made as {@code generated}, once what its first snapshot holds is stored. */
    void begin(String areaId, GeneratedArea generated) {
        areaMaker.begin(areaId, generated);
    }
}
