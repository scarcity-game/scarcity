package com.pessimisticit.scarcity.world.db;

import com.pessimisticit.scarcity.world.engine.AdvanceResult;
import com.pessimisticit.scarcity.world.engine.AreaSnapshot;
import com.pessimisticit.scarcity.world.engine.EffectEntry;
import com.pessimisticit.scarcity.world.engine.LogChange;
import com.pessimisticit.scarcity.world.engine.LogEntry;
import com.pessimisticit.scarcity.world.model.Creature;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Npc;
import com.pessimisticit.scarcity.world.model.Player;
import com.pessimisticit.scarcity.world.model.rules.Death;
import java.util.HashMap;
import java.util.Map;
import java.util.SortedMap;
import java.util.TreeMap;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ObjectNode;

/**
 * What one advance adds to its game's totals (docs/games.md, "Totals and notable events"), counted from the log
 * entries it writes. A game's own are its players and npcs: those it is about.
 */
final class GameTally {

    static final String AREAS_GENERATED = "areasGenerated";

    private final SortedMap<String, Double> totals;
    /** Every entity as the entries read so far leave it, and the entries by seq. */
    private final Map<String, Entity> entities;
    private final Map<Long, LogEntry> entries;

    /** Of an advance from {@code snapshot}. */
    GameTally(AreaSnapshot snapshot) {
        this.totals = new TreeMap<>();
        this.entities = new HashMap<>();
        this.entries = new HashMap<>();
        snapshot.entities().forEach(entity -> entities.put(entity.id(), entity));
    }

    /** What {@code result} adds, by name, none of it 0. */
    SortedMap<String, Double> of(AdvanceResult result) {
        result.log().forEach(this::read);
        result.deaths().forEach(this::count);
        return totals;
    }

    private void read(LogEntry entry) {
        entries.put(entry.seq(), entry);
        if (entry instanceof EffectEntry effect && effect.loggedEffect().type().equals("damage")
                && effect.result() != null && effect.result().has("hpBefore")) {
            hurt(effect);
        }
        entry.changes().forEach(this::follow);
    }

    /** The hp lost, not the blow's damage: what is over is dealt to no one. */
    private void hurt(EffectEntry effect) {
        ObjectNode result = effect.result();
        double lost = result.path("hpBefore").asDouble() - result.path("hpAfter").asDouble();
        Entity target = entities.get(effect.loggedEffect().params().path("target").asString());
        if (own(target)) {
            add("damageTaken", lost);
        } else if (target instanceof Creature && own(dealer(effect))) {
            add("damageDealt", lost);
        }
    }

    /** A melee blow's striker, who may be answering another's action; else whose action caused {@code effect}. */
    private Entity dealer(EffectEntry effect) {
        JsonNode striker = effect.loggedEffect().params().get("striker");
        return striker == null ? actor(effect) : entities.get(striker.asString());
    }

    /** Whose action caused {@code effect}, which is in the same advance; null if it is gone. */
    private Entity actor(LogEntry effect) {
        LogEntry entry = effect;
        while (entry != null && entry.kind() == LogEntry.Kind.EFFECT) {
            entry = entry.cause() == null ? null : entries.get(entry.cause());
        }
        return entry == null || entry.resource() == null ? null : entities.get(entry.resource());
    }

    /** How far one went is how far apart two entries have it: between them it moves in a straight line. */
    private void follow(LogChange change) {
        if (change.state() instanceof Entity entity) {
            Entity before = entities.put(change.id(), entity);
            if (own(entity) && before != null && before.position() != null && change.op() == LogChange.Op.CHANGED) {
                add("metresTravelled", before.position().distanceTo(entity.position()));
            }
        }
    }

    private void count(Death death) {
        if (death.dead() instanceof Creature && !own(death.dead()) && own(death.killer())) {
            add("mobsKilled", 1.0);
        }
    }

    private void add(String name, double amount) {
        if (amount > 0.0) {
            totals.merge(name, amount, Double::sum);
        }
    }

    private static boolean own(Entity entity) {
        return entity instanceof Player || entity instanceof Npc;
    }
}
