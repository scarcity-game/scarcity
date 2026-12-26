package com.pessimisticit.scarcity.world.engine;

import java.util.List;
import java.util.Set;
import tools.jackson.databind.node.ObjectNode;

/** An {@code effect} ran (docs/log.md): what it was, its result, its draws, what it changed and whom it acted upon. */
public final class EffectEntry extends LogEntry {

    /**
     * A resource an effect acted upon that had an action in progress: whether the action was interrupted (not, in
     * recovery).
     */
    public record ActedUpon(String resource, boolean interrupted) {
    }

    /** What an effect did: its result (null: none), its draws and what it changed. */
    record Outcome(ObjectNode result, List<LoggedDraw> draws, List<LogChange> changes) {
    }

    private final LoggedEffect loggedEffect;
    private final ObjectNode result;
    private final List<LoggedDraw> draws;
    private final List<LogChange> changes;
    private final List<ActedUpon> actedUpon;

    EffectEntry(Heading heading, LoggedEffect loggedEffect, Outcome outcome, List<ActedUpon> actedUpon) {
        super(heading.head(), heading.logTag());
        this.loggedEffect = loggedEffect;
        this.result = copy(outcome.result());
        this.draws = List.copyOf(outcome.draws());
        this.changes = List.copyOf(outcome.changes());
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

    @Override
    public List<ActedUpon> actedUpon() {
        return actedUpon;
    }

    @Override
    EffectEntry withVersions(WrittenVersions writtenVersions) {
        return new EffectEntry(heading(), loggedEffect, new Outcome(result, draws, writtenVersions.resolve(changes)),
                actedUpon);
    }

    @Override
    void writeBody(ObjectNode node) {
        putRecord(node, "loggedEffect", loggedEffect);
        putJson(node, "result", result);
    }
}
