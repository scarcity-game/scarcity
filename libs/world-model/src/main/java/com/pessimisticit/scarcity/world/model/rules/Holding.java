package com.pessimisticit.scarcity.world.model.rules;

import com.pessimisticit.scarcity.world.model.Area;
import com.pessimisticit.scarcity.world.model.Cell;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Factions;
import com.pessimisticit.scarcity.world.model.Item;
import java.util.Collections;
import java.util.List;
import java.util.SortedMap;
import java.util.TreeMap;

/** {@link AreaView#holding}: another view, in which one entity, and only that, holds items. */
final class Holding implements AreaView {

    private final AreaView areaView;
    private final String holder;
    private final SortedMap<String, Entity> entities;
    private final SortedMap<String, Item> items;
    private final List<String> held;

    Holding(AreaView areaView, Entity holder, List<Item> held) {
        this.areaView = areaView;
        this.holder = holder.id();
        SortedMap<String, Entity> all = new TreeMap<>(areaView.entities());
        all.put(holder.id(), holder);
        this.entities = Collections.unmodifiableSortedMap(all);
        SortedMap<String, Item> byId = new TreeMap<>();
        held.forEach(item -> byId.put(item.id(), item));
        this.items = Collections.unmodifiableSortedMap(byId);
        this.held = held.stream().map(Item::id).toList();
    }

    @Override
    public String areaId() {
        return areaView.areaId();
    }

    @Override
    public Area area() {
        return areaView.area();
    }

    @Override
    public double time() {
        return areaView.time();
    }

    @Override
    public SortedMap<String, Entity> entities() {
        return entities;
    }

    @Override
    public SortedMap<String, Item> items() {
        return items;
    }

    @Override
    public List<String> itemsIn(String parentId) {
        return parentId.equals(holder) ? held : List.of();
    }

    @Override
    public SortedMap<String, Cell> cells() {
        return areaView.cells();
    }

    @Override
    public Factions factions() {
        return areaView.factions();
    }
}
