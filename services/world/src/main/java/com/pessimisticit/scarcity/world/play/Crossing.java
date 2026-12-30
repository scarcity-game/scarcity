package com.pessimisticit.scarcity.world.play;

import com.pessimisticit.scarcity.world.db.AreaHead;
import com.pessimisticit.scarcity.world.db.AreaMemories;
import com.pessimisticit.scarcity.world.engine.AdvanceResult;
import com.pessimisticit.scarcity.world.engine.AreaSnapshot;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.rules.Arrive;
import com.pessimisticit.scarcity.world.model.rules.Departure;
import com.pessimisticit.scarcity.world.seed.GeneratedAreas.GeneratedArea;
import java.util.LinkedHashSet;
import java.util.Optional;
import java.util.Set;
import org.springframework.stereotype.Component;

/**
 * Carries an entity that left an area by stairs to the area it arrives in
 * (docs/actions.md, "Crossing areas"), in the advance's transaction: makes
 * the area on a first crossing, puts the entity's placeholder there, and, for
 * a player or npc, runs the new area up to the time it left. A mob that followed one arrives
 * when that area gets to the time the mob left, as far behind as it was. The arrival area is then published as
 * a reload, not as deltas (docs/resources.md, "Reload"): its resources are
 * new, or written outside an advance (the placeholder).
 */
@Component
class Crossing {

    private final AreaStorage areaStorage;
    private final Engines engines;
    private final ArrivalStore arrivalStore;

    Crossing(AreaStorage areaStorage, Engines engines, ArrivalStore arrivalStore) {
        this.areaStorage = areaStorage;
        this.engines = engines;
        this.arrivalStore = arrivalStore;
    }

    /**
     * Carries every departure of {@code result}, an advance of {@code fromArea}, and those of the warm-ups they set
     * off; each area arrived in is published once, at the end.
     */
    void carry(String fromArea, AdvanceResult result) {
        Set<String> arrivals = new LinkedHashSet<>();
        carryAll(fromArea, result, arrivals);
        arrivals.forEach(areaStorage::publishReload);
    }

    private void carryAll(String fromArea, AdvanceResult result, Set<String> arrivals) {
        for (Departure departure : result.departures()) {
            arrivals.add(departure.toArea());
            enter(fromArea, result, departure)
                    .ifPresent(warmUp -> carryAll(departure.toArea(), warmUp, arrivals));
        }
    }

    /**
     * Puts the departed in the area it goes to; the warm-up's advance, empty when there was none or nothing happened.
     */
    private Optional<AdvanceResult> enter(String fromArea, AdvanceResult result, Departure departure) {
        GeneratedArea generated = departure.made() ? arrivalStore.make(fromArea, result, departure) : null;
        String toArea = departure.toArea();
        areaStorage.begin(toArea);
        AreaSnapshot snapshot = areaStorage.load(toArea);
        Entity stairs = snapshot.entities().stream()
                .filter(entity -> entity.id().equals(departure.toStairs()))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException(toArea + " has no stairs " + departure.toStairs()));
        boolean leads = departure.entity().occupies();
        // An area whose mobs went after someone may be ahead of the time the traveller left the other at.
        double arrives = Math.max(departure.time(), snapshot.area().time() + Arrive.SOONEST);
        double duration = leads ? Arrive.warmUp(snapshot.area().time(), arrives) : arrives - snapshot.area().time();
        Entity placeholder = new Arrive.Params(duration).placeholder(departure.arriving(arrives), departure.items(),
                stairs.position());
        arrivalStore.place(placeholder, toArea);
        if (generated != null) {
            // The made area's log begins with how it was made, the placeholder already in it.
            arrivalStore.begin(toArea, generated);
        }
        return leads ? warmUp(toArea, areaStorage.begin(toArea), arrives) : Optional.empty();
    }

    /**
     * Runs the area from its placeholder's start to {@code gameTime}; the placeholder's arrival is its end.
     * Its batch isn't published: the crossing publishes a reload.
     */
    private Optional<AdvanceResult> warmUp(String areaId, AreaHead head, double gameTime) {
        AreaSnapshot snapshot = areaStorage.load(areaId);
        AreaMemories areaMemories = areaStorage.memories(areaId);
        Optional<AdvanceResult> result = engines.warmUp(snapshot, gameTime, head.nextSeq(), areaMemories);
        result.ifPresent(advanceResult -> areaStorage.commit(head, snapshot, advanceResult, areaMemories, false));
        return result;
    }
}
