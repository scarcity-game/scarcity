package com.pessimisticit.scarcity.world.model.rules;

import com.pessimisticit.scarcity.world.model.ActionSpec;
import com.pessimisticit.scarcity.world.model.Area;
import com.pessimisticit.scarcity.world.model.Cell;
import com.pessimisticit.scarcity.world.model.Draw;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Factions;
import com.pessimisticit.scarcity.world.model.Heard;
import com.pessimisticit.scarcity.world.model.Item;
import com.pessimisticit.scarcity.world.model.UnseenAttack;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.random.RandomGenerator;

/** An EffectContext that applies changes to a map and records everything else. */
public final class FakeContext implements EffectContext {

    public static final String AREA = "area:00000000-0000-4000-8000-000000000002";

    public record Started(String id, ActionSpec actionSpec) {
    }

    public record Drawn(String forWhat, Draw draw) {
    }

    public final SortedMap<String, Entity> entities;
    public final List<EffectCall<?>> triggered;
    public final List<Started> started;
    public final List<Drawn> draws;
    public final List<String> destroyed;
    public final List<String> created;
    public final List<Departure> departures = new ArrayList<>();
    public final List<Death> deaths = new ArrayList<>();
    /** The last noise each mob was told of. */
    public final Map<String, Heard> heard = new HashMap<>();
    public final Map<String, UnseenAttack> attacked = new HashMap<>();
    /** Whom something happened to notice. */
    public final List<String> alerted = new ArrayList<>();
    /** Whose action set the effect off; null: nobody's that is here. */
    public String source;
    public final SortedMap<String, Item> items = new TreeMap<>();
    public final Map<String, List<String>> held = new HashMap<>();
    public Record result;
    /** The game's faction relations the rules see; the standard ones by default. */
    public Factions factions = Factions.standard();
    private final Area area;
    private final RandomGenerator random;

    public FakeContext(Area area, Map<String, Entity> entities, RandomGenerator random) {
        this.entities = new TreeMap<>();
        this.triggered = new ArrayList<>();
        this.started = new ArrayList<>();
        this.draws = new ArrayList<>();
        this.destroyed = new ArrayList<>();
        this.created = new ArrayList<>();
        this.area = area;
        this.entities.putAll(entities);
        this.random = random;
    }

    @Override
    public String areaId() {
        return AREA;
    }

    @Override
    public Area area() {
        return area;
    }

    @Override
    public SortedMap<String, Entity> entities() {
        return Collections.unmodifiableSortedMap(entities);
    }

    @Override
    public double time() {
        return area.time();
    }

    @Override
    public RandomGenerator random() {
        return random;
    }

    @Override
    public void update(String id, EntityChange change) {
        entities.put(id, change.apply(peek(id)));
    }

    @Override
    public String create(String parentId, Entity state) {
        String id = "entity:created-" + (created.size() + 1);
        entities.put(id, state);
        created.add(id);
        return id;
    }

    @Override
    public SortedMap<String, Item> items() {
        return items;
    }

    @Override
    public List<String> itemsIn(String parentId) {
        return List.copyOf(held.getOrDefault(parentId, List.of()));
    }

    @Override
    public String createItem(String parentId, Item item) {
        peek(parentId);
        String id = "item:created-" + (items.size() + 1);
        items.put(id, item);
        held.computeIfAbsent(parentId, parent -> new ArrayList<>()).add(id);
        return id;
    }

    @Override
    public void updateItem(String id, Item state) {
        peekItem(id);
        items.put(id, state);
    }

    @Override
    public void destroyItem(String id) {
        peekItem(id);
        items.remove(id);
        held.values().forEach(heldItems -> heldItems.remove(id));
    }

    @Override
    public String source() {
        return source;
    }

    @Override
    public void died(Death death) {
        deaths.add(death);
    }

    @Override
    public void depart(Departure departure) {
        departures.add(departure);
    }

    @Override
    public void destroy(String id) {
        peek(id);
        entities.remove(id);
        destroyed.add(id);
    }

    public final SortedMap<String, Cell> cells = new TreeMap<>();

    @Override
    public Factions factions() {
        return factions;
    }

    @Override
    public SortedMap<String, Cell> cells() {
        return cells;
    }

    @Override
    public void updateCell(Cell state) {
        if (!cells.containsKey(state.id())) {
            throw new IllegalArgumentException("no cell " + state.id());
        }
        cells.put(state.id(), state);
    }

    @Override
    public void startAction(String id, ActionSpec actionSpec) {
        started.add(new Started(id, actionSpec));
    }

    @Override
    public void attacked(String id, UnseenAttack unseenAttack) {
        attacked.put(id, unseenAttack);
    }

    @Override
    public void heard(String id, Heard noise) {
        heard.put(id, noise);
    }

    @Override
    public void alert(String id) {
        alerted.add(id);
    }

    @Override
    public void trigger(EffectCall<?> call) {
        triggered.add(call);
    }

    @Override
    public void triggerAs(String entity, EffectCall<?> call) {
        triggered.add(call);
    }

    @Override
    public void result(Record output) {
        result = output;
    }

    @Override
    public <D extends Draw> D draw(String forWhat, D draw) {
        draws.add(new Drawn(forWhat, draw));
        return draw;
    }
}
