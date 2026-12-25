package com.pessimisticit.scarcity.world.engine;

import com.pessimisticit.scarcity.world.model.WorldJson;
import com.pessimisticit.scarcity.world.model.rules.LogTag;
import java.util.List;
import java.util.Set;
import java.util.function.Function;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

/** An {@code effect} ran (docs/log.md): what it was, its result, its draws, what it changed and whom it acted upon. */
public final class EffectEntry extends LogEntry {

    /** A resource an effect acted upon that had an action in progress: whether the action was interrupted (not, in recovery). */
    public record ActedUpon(String resource, boolean interrupted) {
    }

    private final LoggedEffect loggedEffect;
    private final ObjectNode result;
    private final List<LoggedDraw> draws;
    private final List<LogChange> changes;
    private final List<ActedUpon> actedUpon;

    EffectEntry(LogTag logTag, Head head, LoggedEffect loggedEffect, ObjectNode result, List<LoggedDraw> draws,
            List<LogChange> changes, List<ActedUpon> actedUpon) {
        super(head, logTag);
        this.loggedEffect = loggedEffect;
        this.result = copy(result);
        this.draws = List.copyOf(draws);
        this.changes = List.copyOf(changes);
        this.actedUpon = List.copyOf(actedUpon);
    }

    @Override
    public Kind kind() {
        return Kind.EFFECT;
    }

    public LoggedEffect loggedEffect() {
        return loggedEffect;
    }

    /** The effect's result, or null when it has none. */
    public ObjectNode result() {
        return copy(result);
    }

    @Override
    public List<LoggedDraw> draws() {
        return draws;
    }

    @Override
    public List<LogChange> changes() {
        return changes;
    }

    @Override
    Set<String> about() {
        Set<String> about = texts(loggedEffect.params());
        actedUpon.forEach(acted -> about.add(acted.resource()));
        return about;
    }

    public List<ActedUpon> actedUpon() {
        return actedUpon;
    }

    @Override
    EffectEntry withVersions(Function<String, Long> version) {
        return new EffectEntry(logTag(), head(), loggedEffect, result, draws, resolve(changes, version), actedUpon);
    }

    @Override
    void writeBody(ObjectNode node) {
        putRecord(node, "loggedEffect", loggedEffect);
        putJson(node, "result", result);
    }

    @Override
    void writeAfterChanges(ObjectNode node) {
        if (!actedUpon.isEmpty()) {
            ArrayNode actedNode = node.putArray("actedUpon");
            actedUpon.forEach(acted -> actedNode.add(WorldJson.toObject(acted)));
        }
    }
}
