package com.pessimisticit.scarcity.world.engine;

import com.pessimisticit.scarcity.world.model.Item;
import com.pessimisticit.scarcity.world.model.Resource;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * What a character has seen of an area, as {@link Fog} changes it. Each change is noted for the log entry it came with
 * ({@link #takeChanges}), with no version: an advance gives a thing one version, at its end ({@link #versioned}).
 */
final class View {

    private final Map<String, Seen> before;
    private final Map<String, Seen> things;
    private final Map<String, Set<String>> held;
    /** The true state each thing in sight was shown with. */
    private final Map<String, Resource> shown;
    private final Set<String> touched;
    private List<LogChange> changes;

    View(Map<String, Seen> things) {
        this.before = Map.copyOf(things);
        this.things = new LinkedHashMap<>(things);
        this.held = new HashMap<>();
        this.shown = new HashMap<>();
        this.touched = new LinkedHashSet<>();
        this.changes = new ArrayList<>();
        things.forEach((id, seen) -> hold(id, seen.parent()));
    }

    private void hold(String id, String parent) {
        held.computeIfAbsent(parent, _ -> new LinkedHashSet<>()).add(id);
    }

    /** That {@code truth} is how {@code id} is shown already, as an advance finds what the last one left in sight. */
    void alreadyShown(String id, Resource truth) {
        shown.put(id, truth);
    }

    Set<String> ids() {
        return Set.copyOf(things.keySet());
    }

    Seen get(String id) {
        return things.get(id);
    }

    /** Whether {@code id} is in the view and not only remembered: for an item, whether its holder is. */
    boolean inSight(String id) {
        Seen seen = things.get(id);
        return seen != null && !seen.remembered() && (!things.containsKey(seen.parent()) || inSight(seen.parent()));
    }

    /** {@code truth}, in {@code parent}, is in sight. */
    void show(String id, Resource truth, String parent) {
        Seen known = things.get(id);
        if (known != null && !known.remembered() && shown.get(id) == truth) {
            return;
        }
        things.put(id, new Seen(truth, parent));
        shown.put(id, truth);
        hold(id, parent);
        note(id, known == null ? LogChange.Op.CREATED : LogChange.Op.CHANGED);
    }

    /** {@code holder}, in sight, holds just {@code items}. */
    void showItems(String holder, Map<String, Item> items) {
        for (String id : List.copyOf(held.getOrDefault(holder, Set.of()))) {
            if (!items.containsKey(id)) {
                drop(id);
            }
        }
        items.forEach((id, item) -> show(id, item, holder));
    }

    /** {@code id} is out of sight: it stays as it was last seen. */
    void remember(String id) {
        if (inSight(id)) {
            things.put(id, things.get(id).remember());
            note(id, LogChange.Op.CHANGED);
        }
    }

    /** {@code id} is gone, and all it held. */
    void drop(String id) {
        Set<String> inside = held.remove(id);
        if (inside != null) {
            List.copyOf(inside).forEach(this::drop);
        }
        Seen gone = things.get(id);
        held.getOrDefault(gone.parent(), new LinkedHashSet<>()).remove(id);
        shown.remove(id);
        note(id, LogChange.Op.DESTROYED);
        things.remove(id);
    }

    private void note(String id, LogChange.Op op) {
        Seen seen = things.get(id);
        touched.add(id);
        changes.add(new LogChange(id, seen.resource().resourceKind().prefix(), op, null,
                op == LogChange.Op.DESTROYED ? null : seen.resource(),
                op == LogChange.Op.CREATED ? seen.parent() : null));
    }

    /** The changes since the last call, in order. */
    List<LogChange> takeChanges() {
        List<LogChange> taken = changes;
        changes = new ArrayList<>();
        return taken;
    }

    /** Everything seen, each thing that changed at its new version: one more than before, or its own when it is new. */
    Map<String, Seen> versioned() {
        Map<String, Seen> after = new LinkedHashMap<>(things);
        after.replaceAll((id, seen) -> touched.contains(id)
                ? new Seen(seen.resource().withVersion(nextVersion(id, seen.resource())), seen.parent()) : seen);
        return after;
    }

    private long nextVersion(String id, Resource resource) {
        Seen old = before.get(id);
        if (old != null) {
            return old.resource().version() + 1;
        }
        return resource.stored() ? resource.version() : 1L;
    }
}
