package com.pessimisticit.scarcity.world.engine;

import com.pessimisticit.scarcity.world.model.ActionInProgress;
import com.pessimisticit.scarcity.world.model.ActionSpec;
import com.pessimisticit.scarcity.world.model.Area;
import com.pessimisticit.scarcity.world.model.Cell;
import com.pessimisticit.scarcity.world.model.Creature;
import com.pessimisticit.scarcity.world.model.Draw;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Equipment;
import com.pessimisticit.scarcity.world.model.Factions;
import com.pessimisticit.scarcity.world.model.Heard;
import com.pessimisticit.scarcity.world.model.Item;
import com.pessimisticit.scarcity.world.model.Stash;
import com.pessimisticit.scarcity.world.model.UnseenAttack;
import com.pessimisticit.scarcity.world.model.WorldJson;
import com.pessimisticit.scarcity.world.model.rules.Death;
import com.pessimisticit.scarcity.world.model.rules.Departure;
import com.pessimisticit.scarcity.world.model.rules.EffectCall;
import com.pessimisticit.scarcity.world.model.rules.EffectContext;
import com.pessimisticit.scarcity.world.model.rules.EntityChange;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.SortedMap;
import java.util.random.RandomGenerator;
import tools.jackson.databind.node.ObjectNode;

/**
 * What one effect does, collected for its log entry: the changes (each
 * with the state right after this effect), draws, result, the actions it
 * cancelled and the steps it set off.
 */
final class EffectRun implements EffectContext {

    /** An action that was in progress on an entity this effect destroyed. */
    record Cancelled(String entity, ActionInProgress actionInProgress) {
    }

    private final AreaRun areaRun;
    private final RandomGenerator rng;
    private final Work.Origin self;
    private final Decider decider;
    private final List<LogChange> changes;
    private final List<LoggedDraw> draws;
    private final List<Cancelled> cancelled;
    private final List<Work> followUps;
    private final List<Departure> departures;
    private final List<Death> deaths;
    private final Set<String> actedUpon;
    private final Set<String> created;
    private final Set<String> woken;
    private final Set<String> alerted;
    private ObjectNode result;

    /**
     * @param self this effect's time, its own seq (the cause of what it sets off) and its root
     * @param decider told at once what mobs hear
     */
    EffectRun(AreaRun areaRun, RandomGenerator rng, Work.Origin self, Decider decider) {
        this.changes = new ArrayList<>();
        this.draws = new ArrayList<>();
        this.cancelled = new ArrayList<>();
        this.followUps = new ArrayList<>();
        this.departures = new ArrayList<>();
        this.deaths = new ArrayList<>();
        this.actedUpon = new LinkedHashSet<>();
        this.created = new HashSet<>();
        this.woken = new LinkedHashSet<>();
        this.alerted = new LinkedHashSet<>();
        this.areaRun = areaRun;
        this.rng = rng;
        this.self = self;
        this.decider = decider;
    }

    @Override
    public String areaId() {
        return areaRun.areaId();
    }

    @Override
    public Area area() {
        return areaRun.area();
    }

    @Override
    public SortedMap<String, Entity> entities() {
        return areaRun.entities();
    }

    @Override
    public double time() {
        return self.time();
    }

    @Override
    public String source() {
        return self.source();
    }

    @Override
    public RandomGenerator random() {
        return rng;
    }

    @Override
    public void update(String id, EntityChange change) {
        Entity next = change.apply(areaRun.peek(id));
        areaRun.put(id, next);
        actedUpon.add(id);
        record(id, next);
    }

    /** Puts {@code next} in the log changes: into the entity's entry if it has one, else as a new one. */
    private void record(String id, Entity next) {
        for (int i = 0; i < changes.size(); i++) {
            LogChange change = changes.get(i);
            if (change.id().equals(id) && change.op() != LogChange.Op.DESTROYED) {
                changes.set(i, change.withState(next));
                return;
            }
        }
        changes.add(LogChange.changed(id, next));
    }

    @Override
    public String create(String parentId, Entity state) {
        String id = areaRun.create(rng, parentId, state);
        created.add(id);
        changes.add(LogChange.created(id, state, parentId));
        return id;
    }

    @Override
    public SortedMap<String, Item> items() {
        return areaRun.items();
    }

    @Override
    public List<String> itemsIn(String parentId) {
        return areaRun.itemsIn(parentId);
    }

    @Override
    public Optional<String> holderOf(String id) {
        return areaRun.holderOf(id);
    }

    @Override
    public String createItem(String parentId, Item item) {
        String id = areaRun.createItem(rng, parentId, item);
        changes.add(LogChange.itemCreated(id, item, parentId));
        holderChanged(parentId);
        return id;
    }

    @Override
    public void updateItem(String id, Item state) {
        areaRun.putItem(id, state);
        refreshHolder(areaRun.holderOf(id).orElseThrow());
        for (int i = 0; i < changes.size(); i++) {
            LogChange change = changes.get(i);
            if (change.id().equals(id) && change.op() != LogChange.Op.DESTROYED) {
                changes.set(i, change.withState(state));
                return;
            }
        }
        changes.add(LogChange.itemChanged(id, state));
    }

    @Override
    public void destroyItem(String id) {
        String holder = areaRun.destroyItem(id);
        changes.add(LogChange.itemDestroyed(id));
        if (areaRun.peek(holder) instanceof Stash && !areaRun.holdsItems(holder)) {
            destroy(holder);
        } else {
            holderChanged(holder);
        }
    }

    /** The holder is written for its items' sake, so the entry says so, once (docs/log.md). */
    private void holderChanged(String holder) {
        refreshHolder(holder);
        if (changes.stream().noneMatch(change -> change.id().equals(holder))) {
            changes.add(LogChange.changed(holder, areaRun.peek(holder)));
        }
    }

    /**
     * A stash's mass is its items' total, its radius follows it, and it names a prize in it (docs/items.md); a change
     * is logged like any other.
     */
    private void refreshStash(String holder) {
        if (!(areaRun.peek(holder) instanceof Stash stash) || !areaRun.holdsItems(holder)) {
            return;
        }
        Stash next = stash.holding(areaRun.heldBy(holder));
        if (next != stash) {
            areaRun.put(holder, next);
            record(holder, next);
        }
    }

    /** A holder's derived state after its items changed: a stash's size and prize, a creature's {@code wearing},
     * {@code wielding}, {@code wornProtection}, {@code might} and {@code enchantments}. */
    private void refreshHolder(String holder) {
        refreshStash(holder);
        refreshEquipment(holder);
    }

    /**
     * A creature's {@code wearing}, the prototypes of its equipped items in slot order, and {@code wielding}, the
     * weapon of its equipped main-hand item, and {@code wornProtection}, the sum of its equipped items'
     * armour ({@code protection × coverage}), and its {@code enchantments} (docs/items.md).
     */
    private void refreshEquipment(String holder) {
        if (!(areaRun.peek(holder) instanceof Creature creature)) {
            return;
        }
        Entity next = new Equipment(creature, List.copyOf(areaRun.heldBy(holder).values())).refreshed(areaRun.time());
        if (next != creature) {
            areaRun.put(holder, next);
            record(holder, next);
        }
    }

    @Override
    public void depart(Departure departure) {
        departures.add(departure);
    }

    @Override
    public void died(Death death) {
        deaths.add(death);
    }

    @Override
    public void destroy(String id) {
        Entity last = areaRun.destroy(id);
        if (last.actionInProgress() != null) {
            cancelled.add(new Cancelled(id, last.actionInProgress()));
        }
        changes.add(LogChange.destroyed(id));
    }

    @Override
    public Factions factions() {
        return areaRun.factions();
    }

    @Override
    public SortedMap<String, Cell> cells() {
        return areaRun.cells();
    }

    @Override
    public void updateCell(Cell state) {
        areaRun.putCell(state);
        for (int i = 0; i < changes.size(); i++) {
            LogChange change = changes.get(i);
            if (change.id().equals(state.id())) {
                changes.set(i, change.withState(state));
                return;
            }
        }
        changes.add(LogChange.cellChanged(state.id(), state));
    }

    @Override
    public void startAction(String id, ActionSpec actionInProgress) {
        followUps.add(new Work.StartAction(id, actionInProgress, self));
    }

    @Override
    public void attacked(String id, UnseenAttack unseenAttack) {
        decider.attacked(id, unseenAttack);
    }

    @Override
    public void heard(String id, Heard heard) {
        decider.heard(id, heard);
        if (areaRun.peek(id).dormant()) {
            woken.add(id);
        }
    }

    @Override
    public void trigger(EffectCall<?> call) {
        followUps.add(new Work.RunEffect(call, self));
    }

    @Override
    public void triggerAs(String entity, EffectCall<?> call) {
        followUps.add(new Work.RunEffect(call, new Work.Origin(self.time(), self.cause(), self.root(), entity)));
    }

    @Override
    public void result(Record record) {
        this.result = record == null ? null : WorldJson.MODEL.toObject(record);
    }

    @Override
    public <D extends Draw> D draw(String forWhat, D draw) {
        draws.add(new LoggedDraw(forWhat, draw));
        return draw;
    }

    EffectEntry.Outcome outcome() {
        return new EffectEntry.Outcome(result, draws, changes);
    }

    List<Cancelled> cancelled() {
        return cancelled;
    }

    /**
     * The existing resources this effect changed, in order: the ones to interrupt (the engine leaves out its source).
     */
    List<String> actedUpon() {
        return actedUpon.stream().filter(id -> !created.contains(id)).toList();
    }

    @Override
    public void alert(String id) {
        alerted.add(id);
    }

    /** Whom something happened to notice: a watchful action of theirs ends. */
    Set<String> alerted() {
        return alerted;
    }

    /** The dormant mobs that heard something: the ones to wake. */
    Set<String> woken() {
        return woken;
    }

    List<Departure> departures() {
        return departures;
    }

    List<Death> deaths() {
        return deaths;
    }

    List<Work> followUps() {
        return followUps;
    }
}
