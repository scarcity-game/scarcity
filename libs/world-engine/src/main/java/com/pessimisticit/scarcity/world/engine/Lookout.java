package com.pessimisticit.scarcity.world.engine;

import com.pessimisticit.scarcity.world.model.ActionInProgress;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Mob;
import com.pessimisticit.scarcity.world.model.WorldJson;
import com.pessimisticit.scarcity.world.model.rules.AreaView;
import com.pessimisticit.scarcity.world.model.rules.Catalogue;
import com.pessimisticit.scarcity.world.model.rules.Sight;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import tools.jackson.databind.node.ObjectNode;

/**
 * Who comes into the sight of those whose action is watchful (docs/actions.md, "Interruption"): the mobs one sees now
 * and didn't at the last look. It looks after every event, not in between, so a mob may come a step into sight first.
 */
final class Lookout {

    private final AreaView areaView;
    private final Catalogue catalogue;
    private final Map<String, Watch> watches;

    Lookout(AreaView areaView, Catalogue catalogue) {
        this.areaView = areaView;
        this.catalogue = catalogue;
        this.watches = new HashMap<>();
    }

    /** One's watch for the length of {@code action}, by its start's seq, from where it stands. */
    private record Watch(long action, Sight sight, Set<String> seen) {
    }

    /** {@code mob} came into the sight of {@code watcher}, whose {@code action} it ends. */
    record Sighting(String watcher, long action, String mob) {

        /** What the log says of it. */
        ObjectNode result() {
            return WorldJson.MODEL.toObject(new Seen(mob));
        }

        private record Seen(String sees) {
        }
    }

    /** Whether {@code id} is busy with a watchful action. */
    boolean watches(String id) {
        ActionInProgress action = areaView.exists(id) ? areaView.peek(id).actionInProgress() : null;
        return action != null && catalogue.watchful(action);
    }

    /** Every watcher looks round; the first look of an action finds nobody new. */
    List<Sighting> look() {
        List<Sighting> sightings = new ArrayList<>();
        areaView.entities().keySet().stream().filter(this::watches).forEach(id -> {
            long action = areaView.peek(id).actionInProgress().seq();
            newcomer(id, action).ifPresent(mob -> sightings.add(new Sighting(id, action, mob)));
        });
        return sightings;
    }

    private Optional<String> newcomer(String watcher, long action) {
        Watch before = watches.get(watcher);
        boolean first = before == null || before.action() != action;
        Sight sight = first ? Sight.of(areaView.peek(watcher), areaView) : before.sight();
        Set<String> seen = new HashSet<>();
        areaView.entities().forEach((id, entity) -> {
            if (isCreature(entity) && !id.equals(watcher) && sight.perceives(entity)) {
                seen.add(id);
            }
        });
        watches.put(watcher, new Watch(action, sight, seen));
        return first ? Optional.empty() : seen.stream().filter(id -> !before.seen().contains(id)).sorted().findFirst();
    }

    /** A living mob: a pebble in flight is one too, but has no hp. */
    private static boolean isCreature(Entity entity) {
        return entity instanceof Mob && entity.hp() != null && entity.position() != null;
    }
}
