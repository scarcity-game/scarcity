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
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Ids;
import com.pessimisticit.scarcity.world.model.Resource;
import com.pessimisticit.scarcity.world.model.ResourceKind;
import com.pessimisticit.scarcity.world.model.rules.Arrive;
import com.pessimisticit.scarcity.world.model.rules.Departure;
import com.pessimisticit.scarcity.world.seed.FilledStash;
import com.pessimisticit.scarcity.world.seed.Inhabitant;
import com.pessimisticit.scarcity.world.seed.Levels;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.random.RandomGenerator;
import org.springframework.stereotype.Component;

/**
 * Carries an entity that left an area by stairs to the area it arrives in
 * (docs/actions.md, "Crossing areas"), in the advance's transaction: makes
 * the level on a first crossing, puts the entity's placeholder there, and, for
 * a player or npc, runs the new area up to the time it left. A mob that followed one arrives
 * when that area gets to the time the mob left, as far behind as it was. The arrival area is then published as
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
     * Carries every departure of {@code result}, an advance of {@code fromArea}, and those of the warm-ups they set
     * off; each area arrived in is published once, at the end.
     */
    void carry(String fromArea, AdvanceResult result) {
        Set<String> arrivals = new LinkedHashSet<>();
        carryAll(fromArea, result, arrivals);
        arrivals.forEach(area -> areaRepository.publishReload(area, areaLocks.begin(area).lastSeq(), null));
    }

    private void carryAll(String fromArea, AdvanceResult result, Set<String> arrivals) {
        for (Departure departure : result.departures()) {
            arrivals.add(departure.toArea());
            enter(fromArea, result, departure)
                    .ifPresent(warmUp -> carryAll(departure.toArea(), warmUp, arrivals));
        }
    }

    /** Puts the departed in the area it goes to; the warm-up's advance, empty when there was none or nothing happened. */
    private Optional<AdvanceResult> enter(String fromArea, AdvanceResult result, Departure departure) {
        Levels.Level level = departure.made()
                ? spans.in("world.crossing.make", () -> make(fromArea, result, departure)) : null;
        String toArea = departure.toArea();
        areaLocks.begin(toArea);
        AreaSnapshot snapshot = spans.in("world.area.load", () -> areaRepository.load(toArea));
        Entity stairs = snapshot.entities().stream().filter(entity -> entity.id().equals(departure.toStairs())).findFirst()
                .orElseThrow(() -> new IllegalStateException(toArea + " has no stairs " + departure.toStairs()));
        boolean leads = departure.entity().occupies();
        // An area whose mobs went after someone may be ahead of the time the traveller left the other at.
        double arrives = Math.max(departure.time(), snapshot.area().time() + Arrive.SOONEST);
        double duration = leads ? Arrive.warmUp(snapshot.area().time(), arrives) : arrives - snapshot.area().time();
        Entity placeholder = Arrive.placeholder(departure.arriving(arrives), departure.items(), stairs.position(),
                duration);
        resourceStore.create(placeholder.withId(Ids.newId(ResourceKind.ENTITY, rng)), toArea);
        if (level != null) {
            // The made level's log begins with how it was made, the placeholder already in it.
            levelMaker.begin(toArea, level);
        }
        return leads ? warmUp(toArea, areaLocks.begin(toArea), arrives) : Optional.empty();
    }

    /**
     * Makes the level below {@code fromArea}, generated (#172, #311, {@link Levels}): its stairs up,
     * stairs down, mobs with their gear, walls, and the finds on its floor.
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
        List<FilledStash> finds = level.finds().stream().map(find -> find.withId(Ids.newId(ResourceKind.ENTITY, rng))).toList();
        finds.forEach(find -> children.add(find.stash()));
        resourceStore.applyChildren(toArea, children, List.of(), null);
        mobs.forEach(mob -> mob.storeItems(resourceStore));
        finds.forEach(find -> find.storeItems(resourceStore));
        return level;
    }

    /**
     * Runs the area from its placeholder's start to {@code gameTime}; the placeholder's arrival is its end.
     * Its batch isn't published: the crossing publishes a reload.
     */
    private Optional<AdvanceResult> warmUp(String areaId, AreaHead head, double gameTime) {
        AreaSnapshot snapshot = spans.in("world.area.load", () -> areaRepository.load(areaId));
        AreaMemories areaMemories = mobMemories.load(areaId);
        Optional<AdvanceResult> result = spans.in("world.engine.warm-up",
                () -> engines.warmUp(snapshot, gameTime, head.nextSeq(), areaMemories));
        result.ifPresent(advanceResult -> spans.in("world.area.commit",
                () -> {
                    areaRepository.commit(head, snapshot, advanceResult, null, false);
                    mobMemories.save(areaMemories);
                }));
        return result;
    }
}
