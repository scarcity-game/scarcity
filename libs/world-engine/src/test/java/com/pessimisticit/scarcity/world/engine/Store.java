package com.pessimisticit.scarcity.world.engine;

import com.pessimisticit.scarcity.combat.Combat;
import com.pessimisticit.scarcity.world.model.Area;
import com.pessimisticit.scarcity.world.model.Cell;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Item;
import com.pessimisticit.scarcity.world.model.rules.Catalogue;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.random.RandomGenerator;

/**
 * What the caller (#112) will do around the engine, in memory: hold the
 * area, apply each result as the next snapshot, keep the log and the roots,
 * and check {@link Invariants} after every advance.
 */
final class Store {

    private final Catalogue catalogue;
    private Area area;
    private final SortedMap<String, Entity> entities;
    private final SortedMap<String, Item> items = new TreeMap<>();
    private final Map<String, String> holderOf = new HashMap<>();
    private final SortedMap<String, Cell> cells = new TreeMap<>();
    private final Map<Long, Long> roots;
    private final List<LogEntry> log;
    private long nextSeq;

    Store(Area area, Catalogue catalogue) {
        this.entities = new TreeMap<>();
        this.roots = new HashMap<>();
        this.log = new ArrayList<>();
        this.nextSeq = 1;
        this.area = area;
        this.catalogue = catalogue;
    }

    Store(Area area) {
        this(area, Combat.standard());
    }

    Store put(String id, Entity state) {
        entities.put(id, state.withId(id).withVersion(1));
        return this;
    }

    /** Adds a stored item (version 1) to {@code holder}, an entity already put. */
    Store putItem(String holder, String id, Item item) {
        items.put(id, item.withId(id).withVersion(1));
        holderOf.put(id, holder);
        return this;
    }

    /** Adds the area's cells (stored ones, version 1). */
    Store putCells(List<Cell> areaCells) {
        areaCells.forEach(cell -> cells.put(cell.id(), cell.withVersion(1)));
        return this;
    }

    Cell cell(String id) {
        return cells.get(id);
    }

    /** Continue an older log: the next entry is {@code seq}, and {@code roots} are known. */
    Store logFrom(long seq, Map<Long, Long> knownRoots) {
        nextSeq = seq;
        roots.putAll(knownRoots);
        return this;
    }

    AreaSnapshot snapshot() {
        SortedMap<String, List<Item>> held = new TreeMap<>();
        items.forEach((id, item) -> held.computeIfAbsent(holderOf.get(id), holder -> new ArrayList<>()).add(item));
        return new AreaSnapshot(area, List.copyOf(entities.values()), held, roots, cells);
    }

    Optional<AdvanceResult> refresh(long seq) {
        return new Engine(catalogue).refresh(snapshot(), seq);
    }

    AdvanceResult advance(Intent intent, RandomGenerator rng) {
        return advance(intent, rng, Decider.NONE);
    }

    AdvanceResult advance(Intent intent, RandomGenerator rng, Decider decider) {
        AreaSnapshot before = snapshot();
        AdvanceResult result = new Engine(catalogue, decider).advance(before, intent, rng, nextSeq);
        Invariants.check(before, result, nextSeq);
        if (decider == Decider.NONE) {
            Invariants.intents(result, 1);
        }
        apply(result);
        return result;
    }

    /** Warms the area up to {@code until} and applies the result, if anything happened. */
    Optional<AdvanceResult> warmUp(double until, RandomGenerator rng) {
        return warmUp(until, rng, Decider.NONE);
    }

    Optional<AdvanceResult> warmUp(double until, RandomGenerator rng, Decider decider) {
        AreaSnapshot before = snapshot();
        Optional<AdvanceResult> warmedUp = new Engine(catalogue, decider).warmUp(before, until, rng, nextSeq);
        warmedUp.ifPresent(result -> {
            Invariants.checkWarmUp(before, result, nextSeq);
            if (decider == Decider.NONE) {
                Invariants.intents(result, 0);
            }
            apply(result);
        });
        return warmedUp;
    }

    private void apply(AdvanceResult result) {
        area = result.area();
        for (Write write : result.writes()) {
            if (write.cell()) {
                cells.put(write.id(), (Cell) write.resource());
            } else if (write.item()) {
                applyItem(write);
            } else if (write.op() == Write.Op.DESTROYED) {
                entities.remove(write.id());
            } else {
                entities.put(write.id(), write.entity());
            }
        }
        result.log().forEach(entry -> roots.put(entry.seq(), entry.root()));
        log.addAll(result.log());
        nextSeq = result.lastSeq() + 1;
        Invariants.afterApply(area, entities.values());
    }

    private void applyItem(Write write) {
        if (write.op() == Write.Op.DESTROYED) {
            items.remove(write.id());
            holderOf.remove(write.id());
        } else {
            items.put(write.id(), (Item) write.resource());
            holderOf.put(write.id(), write.parent());
        }
    }

    /** The items {@code holder} holds, by id. */
    SortedMap<String, Item> itemsIn(String holder) {
        SortedMap<String, Item> out = new TreeMap<>();
        items.forEach((id, item) -> {
            if (holder.equals(holderOf.get(id))) {
                out.put(id, item);
            }
        });
        return out;
    }

    SortedMap<String, Item> items() {
        return items;
    }

    Area area() {
        return area;
    }

    Entity state(String id) {
        return entities.get(id);
    }

    long version(String id) {
        return entities.get(id).version();
    }

    boolean has(String id) {
        return entities.containsKey(id);
    }

    SortedMap<String, Entity> entities() {
        return entities;
    }

    List<LogEntry> log() {
        return log;
    }

    long nextSeq() {
        return nextSeq;
    }
}
