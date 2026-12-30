package com.pessimisticit.scarcity.world.engine;

import com.pessimisticit.scarcity.world.model.Area;
import com.pessimisticit.scarcity.world.model.Capacity;
import com.pessimisticit.scarcity.world.model.Cell;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Placeholder;
import com.pessimisticit.scarcity.world.model.Resource;
import com.pessimisticit.scarcity.world.model.ResourceKind;
import com.pessimisticit.scarcity.world.model.Turn;
import com.pessimisticit.scarcity.world.model.rules.LookRound;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * What a player is shown of an area (docs/resources.md, "What a player sees"): what the character perceives, by the
 * same line of sight as a mob, and the rest of what it has seen, as it last saw it. It follows an advance through its
 * log, so what crosses the character's sight within it is seen where it was then. Pure, no draws, and it changes
 * nothing of the game.
 */
public final class Fog {

    /** How far, in metres, a character with no {@code vision} of its own sees. */
    static final double SIGHT = 10.0;

    private final TrueArea truth;
    private final Area areaBefore;
    private final View view;
    /** The character's last look round; null while it isn't in the area. */
    private LookRound look;
    /** How far it saw then, in metres. */
    private double range;

    private Fog(AreaSnapshot snapshot, SeenArea known) {
        this.truth = new TrueArea(snapshot);
        this.areaBefore = known.area();
        this.view = new View(known.things());
        known.things().forEach((id, seen) -> {
            if (view.inSight(id)) {
                truth.state(id, seen.parent()).ifPresent(state -> view.alreadyShown(id, state));
            }
        });
        lookRound(snapshot.area().time());
    }

    /** Over an area nothing has been seen of yet. */
    public static Fog fresh(AreaSnapshot snapshot) {
        return new Fog(snapshot, new SeenArea(snapshot.area(), Map.of()));
    }

    /** Over an area of which {@code known} was seen up to {@code snapshot}. */
    public static Fog over(AreaSnapshot snapshot, SeenArea known) {
        return new Fog(snapshot, known);
    }

    /** What has been seen so far. */
    public SeenArea seen() {
        return new SeenArea(told(areaBefore), view.versioned());
    }

    /** {@code result}, the advance of the area this is over, as the character perceived it. */
    public SeenAdvance follow(AdvanceResult result) {
        List<Perceived> kept = new ArrayList<>();
        result.log().forEach(entry -> {
            Perceived perceived = step(entry);
            if (perceived.kept()) {
                kept.add(perceived);
            }
        });
        Area after = told(result.area()).withId(areaBefore.id()).withVersion(areaBefore.version() + 1);
        SeenArea seen = new SeenArea(after, view.versioned());
        return new SeenAdvance(seen, kept.stream().map(perceived -> perceived.entry(seen)).toList());
    }

    private Perceived step(LogEntry entry) {
        Set<String> about = entry.about();
        Set<String> inSight = new HashSet<>();
        about.stream().filter(view::inSight).forEach(inSight::add);
        boolean again = false;
        for (LogChange change : entry.changes()) {
            again |= truth.apply(change) || look != null && change.id().equals(look.sight().viewer().id());
        }
        if (again || look == null
                || range(truth.entity(look.sight().viewer().id()).orElseThrow(), entry.time()) != range) {
            lookRound(entry.time());
        } else {
            entry.changes().forEach(this::glance);
        }
        Set<String> after = new HashSet<>();
        about.stream().filter(view::inSight).forEach(after::add);
        inSight.addAll(after);
        return new Perceived(entry, view.takeChanges(), inSight, after);
    }

    private static double range(Entity viewer, double time) {
        return viewer.changed(Capacity.VISION, viewer.vision() == null ? SIGHT : viewer.vision(), time);
    }

    /**
     * Looks at everything again: the character moved or sees farther or less far, or something it can't see through
     * moved.
     */
    private void lookRound(double time) {
        look = truth.viewer().map(viewer -> {
            range = range(viewer, time);
            return new LookRound(viewer, range, time, truth.entities(), truth.cells());
        }).orElse(null);
        Set<String> seen = look == null ? Set.of() : showAll();
        for (String id : view.ids()) {
            if (!seen.contains(id) && ResourceKind.ofId(id) != ResourceKind.ITEM) {
                lose(id);
            }
        }
    }

    /** Shows every cell and entity in sight; their ids. */
    private Set<String> showAll() {
        List<Entity> perceived = truth.entities().stream().filter(this::perceives).toList();
        List<Entity> bodies = perceived.stream().filter(entity -> entity.polygon() == null).toList();
        Set<String> seen = new HashSet<>();
        look.inRange().stream().filter(cell -> look.perceives(cell, bodies)).forEach(cell -> {
            view.show(cell.id(), cell, areaBefore.id());
            seen.add(cell.id());
        });
        perceived.forEach(this::show);
        perceived.forEach(entity -> seen.add(entity.id()));
        truth.entities().stream().filter(wall -> wall.cell() != null && seen.contains(wall.cell())).forEach(wall -> {
            show(wall);
            seen.add(wall.id());
        });
        return seen;
    }

    private boolean perceives(Entity entity) {
        return entity.id().equals(look.sight().viewer().id()) || !(entity instanceof Placeholder) && inView(entity);
    }

    /**
     * An older generated level's walls name no cell: they are seen by their faces, as their cells are, not whenever
     * in range.
     */
    private boolean inView(Entity entity) {
        return entity.cell() == null && entity.polygon() != null
                ? look.sight().seesFaces(entity)
                : look.perceives(entity);
    }

    private void show(Entity entity) {
        view.show(entity.id(), entity, areaBefore.id());
        view.showItems(entity.id(), truth.itemsOf(entity.id()));
    }

    /** Looks at the one thing that changed, or at what holds it. */
    private void glance(LogChange change) {
        String id = change.type().equals(ResourceKind.ITEM.prefix())
                ? truth.holderOf(change.id()).orElse(null)
                : change.id();
        if (id == null) {
            return;
        }
        truth.entity(id).filter(this::perceives).ifPresentOrElse(this::show, () -> lose(id));
    }

    /** {@code id} is not in sight: it is remembered, unless the character saw it go or sees that it isn't there. */
    private void lose(String id) {
        Seen seen = view.get(id);
        if (seen == null) {
            return;
        }
        if (gone(id, seen.resource(), seen.remembered())) {
            view.drop(id);
        } else {
            view.remember(id);
        }
    }

    private boolean gone(String id, Resource last, boolean remembered) {
        boolean there = truth.has(id);
        if (!there && !remembered) {
            return true;
        }
        if (look == null) {
            return false;
        }
        if (last instanceof Cell cell) {
            return look.sight().perceives(cell);
        }
        Entity entity = (Entity) last;
        return entity.cell() == null ? inView(entity) : !there && view.inSight(entity.cell());
    }

    /** The area without the turns of those out of sight; whose turn it is stays unsaid when it is one of them. */
    private Area told(Area area) {
        List<Turn> queue = area.queue();
        if (queue.isEmpty() || !view.inSight(queue.getFirst().entity())) {
            return area.withQueue(List.of());
        }
        return area.withQueue(queue.stream().filter(turn -> view.inSight(turn.entity())).toList());
    }
}
