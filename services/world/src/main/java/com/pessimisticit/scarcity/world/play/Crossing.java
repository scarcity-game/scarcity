package com.pessimisticit.scarcity.world.play;

import com.pessimisticit.scarcity.observability.Spans;
import com.pessimisticit.scarcity.resourcemodel.ResourceStore;
import com.pessimisticit.scarcity.world.db.AreaHead;
import com.pessimisticit.scarcity.world.db.AreaMemories;
import com.pessimisticit.scarcity.world.db.AreaRepository;
import com.pessimisticit.scarcity.world.db.MobMemories;
import com.pessimisticit.scarcity.world.engine.AdvanceResult;
import com.pessimisticit.scarcity.world.engine.AreaSnapshot;
import com.pessimisticit.scarcity.world.levels.LevelMaker;
import com.pessimisticit.scarcity.world.model.Controller;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Ids;
import com.pessimisticit.scarcity.world.model.Resource;
import com.pessimisticit.scarcity.world.model.ResourceKind;
import com.pessimisticit.scarcity.world.model.rules.Arrive;
import com.pessimisticit.scarcity.world.model.rules.Departure;
import com.pessimisticit.scarcity.world.seed.Inhabitant;
import com.pessimisticit.scarcity.world.seed.Levels;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.random.RandomGenerator;
import org.springframework.stereotype.Component;

/**
 * Carries an entity that left an area by stairs to the area it arrives in
 * (docs/actions.md, "Crossing areas"), in the advance's transaction: makes
 * the level on a first crossing, puts the entity's placeholder there, and
 * runs the new area up to game time. The arrival area is then published as
 * a reload, not as deltas (docs/resources.md, "Reload"): its resources are
 * new, or written outside an advance (the placeholder).
 */
@Component
class Crossing {

    private final ResourceStore resourceStore;
    private final AreaLocks areaLocks;
    private final AreaRepository areaRepository;
    private final MobMemories mobMemories;
    private final Engines engines;
    private final RandomGenerator rng;
    private final LevelMaker levelMaker;
    private final Spans spans;

    Crossing(ResourceStore resourceStore, AreaLocks areaLocks, AreaRepository areaRepository,
            MobMemories mobMemories, Engines engines, RandomGenerator rng, LevelMaker levelMaker, Spans spans) {
        this.spans = spans;
        this.resourceStore = resourceStore;
        this.areaLocks = areaLocks;
        this.areaRepository = areaRepository;
        this.mobMemories = mobMemories;
        this.engines = engines;
        this.rng = rng;
        this.levelMaker = levelMaker;
    }

    /**
     * Carries every departure of {@code result}, an advance of {@code fromArea}.
     *
     * @return the area of the last departure, null if there were none
     */
    String carry(String fromArea, AdvanceResult result) {
        String arrival = null;
        for (Departure departure : result.departures()) {
            arrival = carry(fromArea, result, departure);
        }
        return arrival;
    }

    private String carry(String fromArea, AdvanceResult result, Departure departure) {
        double gameTime = result.area().time();
        Levels.Level level = departure.made()
                ? spans.in("world.crossing.make", () -> make(fromArea, result, departure)) : null;
        String toArea = departure.toArea();
        if (departure.entity().controller() instanceof Controller.Service) {
            mobMemories.left(departure.entity().id(), fromArea);
        }
        areaLocks.begin(toArea);
        AreaSnapshot snapshot = spans.in("world.area.load", () -> areaRepository.load(toArea));
        Entity stairs = snapshot.entities().stream().filter(entity -> entity.id().equals(departure.toStairs())).findFirst()
                .orElseThrow(() -> new IllegalStateException(toArea + " has no stairs " + departure.toStairs()));
        double duration = Arrive.warmUp(snapshot.area().time(), gameTime);
        Entity placeholder = Arrive.placeholder(departure.entity(), departure.items(), stairs.position(),
                duration);
        resourceStore.create(placeholder.withId(Ids.newId(ResourceKind.ENTITY, rng)), toArea);
        if (level != null) {
            // The made level's log begins with how it was made, the placeholder already in it.
            levelMaker.begin(toArea, level);
        }
        long logSeq = warmUp(toArea, areaLocks.begin(toArea), gameTime);
        areaRepository.publishReload(toArea, logSeq, null);
        return toArea;
    }

    /**
     * Makes the level below {@code fromArea}, generated (#172, #311, {@link Levels}): its stairs up,
     * stairs down, mobs with their gear, and walls.
     */
    private Levels.Level make(String fromArea, AdvanceResult result, Departure departure) {
        String game = resourceStore.parentOf(fromArea)
                .orElseThrow(() -> new IllegalStateException(fromArea + " is not in a game"));
        Levels.Level level = levelMaker.make(result.area().depth() + 1);
        String toArea = departure.toArea();
        resourceStore.create(level.area().withId(toArea), game);
        List<Resource> children = new ArrayList<>();
        children.add(level.stairsUp(departure.fromStairs(), fromArea).withId(departure.toStairs()));
        children.add(level.stairsDown().withId(Ids.newId(ResourceKind.ENTITY, rng)));
        List<Inhabitant> mobs = level.mobs().stream().map(mob -> mob.withId(Ids.newId(ResourceKind.ENTITY, rng))).toList();
        mobs.forEach(mob -> children.add(mob.creature()));
        for (Entity wall : level.walls()) {
            children.add(wall.withId(Ids.newId(ResourceKind.ENTITY, rng)));
        }
        children.addAll(level.cells());
        resourceStore.applyChildren(toArea, children, List.of(), null);
        mobs.forEach(mob -> mob.storeItems(resourceStore));
        return level;
    }

    /**
     * Runs the area from its placeholder's start to game time; the placeholder's arrival is its end.
     * Its batch isn't published: the crossing publishes a reload.
     *
     * @return the area's log head afterwards
     */
    private long warmUp(String areaId, AreaHead head, double gameTime) {
        AreaSnapshot snapshot = spans.in("world.area.load", () -> areaRepository.load(areaId));
        AreaMemories areaMemories = mobMemories.load(areaId);
        Optional<AdvanceResult> result = spans.in("world.engine.warm-up",
                () -> engines.warmUp(snapshot, gameTime, head.nextSeq(), areaMemories));
        result.ifPresent(advanceResult -> spans.in("world.area.commit",
                () -> {
                    areaRepository.commit(head, snapshot, advanceResult, null, false);
                    mobMemories.save(areaMemories);
                }));
        return result.map(AdvanceResult::lastSeq).orElse(head.lastSeq());
    }
}
