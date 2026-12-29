package com.pessimisticit.scarcity.world.engine;

import com.pessimisticit.scarcity.world.model.ActionInProgress;
import com.pessimisticit.scarcity.world.model.Area;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.Timing;
import com.pessimisticit.scarcity.world.model.WorldJson;
import com.pessimisticit.scarcity.world.model.rules.Contacts;
import com.pessimisticit.scarcity.world.model.rules.Motion;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.stream.Stream;
import tools.jackson.databind.node.ObjectNode;

/**
 * The contact forecast (docs/actions.md, "Interruption"): the earliest time at which a moving
 * channel's edge touches another entity's shape (a wall's among them), from the straight lines and speeds
 * the channels have now. Computed again after every event, so what appears in a mover's way, or a
 * mover that starts toward another, is found at once. And the time at which one gets as near to
 * another as it is to stop ({@link Motion#upTo}), from the same lines.
 */
final class Forecast {

    /** What an {@link Event} is. */
    enum Kind {
        /** The entity's action ends, or its behaviour picks one. */
        DUE,
        /** The forecast first touch of the moving entity with another. */
        CONTACT,
        /** The moving entity has come as near to the {@code other} as it is to stop ({@link Motion#upTo}). */
        NEAR,
        /** The moving entity's pace changes on the way ({@link Motion#until}), so the forecast holds only to here. */
        PACE
    }

    /**
     * An entity's next event; {@code other} is whom it touches or has come near to, else null. Ordered by the entity's
     * id, a contact by the lower id of the two.
     */
    record Event(double time, String entity, String other, Kind kind) {
        Event(double time, String entity) {
            this(time, entity, null, Kind.DUE);
        }

        String id() {
            return kind != Kind.CONTACT || entity.compareTo(other) < 0 ? entity : other;
        }

        boolean before(Event event) {
            return event == null || time < event.time || time == event.time && id().compareTo(event.id()) < 0;
        }
    }

    /** The {@code result} of a {@code contact} entry. */
    private record ContactBody(List<String> resources, List<Position> at, double distance) {
    }

    /** How an entity's channel moves it; empty for one that doesn't. */
    @FunctionalInterface
    interface Movers {
        Optional<Motion> motionOf(String id, Entity state);
    }

    private final AreaRun areaRun;
    private final Movers movers;

    Forecast(AreaRun areaRun, Movers movers) {
        this.areaRun = areaRun;
        this.movers = movers;
    }

    /**
     * The earliest contact of the channels that are moving, from where they are as of {@code at}, or change of
     * their pace, or end of one that is near enough; null when none falls before its channel's end.
     */
    Event next(double at) {
        Map<String, Motion> motions = new TreeMap<>();
        Map<String, ActionInProgress> actions = new TreeMap<>();
        for (Map.Entry<String, Entity> e : areaRun.entities().entrySet()) {
            ActionInProgress action = e.getValue().actionInProgress();
            if (action != null && action.timing() == Timing.CHANNEL) {
                movers.motionOf(e.getKey(), e.getValue()).ifPresent(motion -> motions.put(e.getKey(), motion));
                actions.put(e.getKey(), action);
            }
        }
        Event best = null;
        for (Map.Entry<String, Motion> m : motions.entrySet()) {
            for (Event event : ahead(m.getKey(), motions, actions.get(m.getKey()), at)) {
                best = event.before(best) ? event : best;
            }
        }
        return best;
    }

    /** What happens to the mover {@code id} before its {@code action} ends, if nothing else does first. */
    private List<Event> ahead(String id, Map<String, Motion> motions, ActionInProgress action, double at) {
        Motion motion = motions.get(id);
        Contacts contacts = new Contacts(areaRun, motions);
        Contacts.Contact contact = contacts.first(id, motion);
        double early = action.end() - Contacts.TOUCH;
        List<Event> events = new ArrayList<>();
        if (at + contact.time() < early) {
            events.add(new Event(at + contact.time(), id, contact.other(), Kind.CONTACT));
        }
        double near = at + contacts.nearing(id, motion, at > action.start());
        if (near < early) {
            events.add(new Event(near, id, motion.upTo().entity(), Kind.NEAR));
        }
        if (motion.until() < action.end()) {
            events.add(new Event(motion.until(), id, null, Kind.PACE));
        }
        return events;
    }

    /** Whom {@code event}, a contact, stops: the mover, and what it touches if that is moving too. By id. */
    List<String> stoppedBy(Event event) {
        ActionInProgress action = areaRun.peek(event.other()).actionInProgress();
        return action != null && action.timing() == Timing.CHANNEL
                ? Stream.of(event.entity(), event.other()).sorted().toList() : List.of(event.entity());
    }

    /**
     * The {@code contact} entry's result: the resources, where each is, and the distance between
     * them (the sum of the radii, or the mover's radius for a polygon; {@link Area#radiusBetween}).
     */
    ObjectNode result(Event event) {
        Entity mover = areaRun.peek(event.entity());
        Entity other = areaRun.peek(event.other());
        double reach = other.shape().contactDistance(areaRun.area().radiusBetween(mover, other));
        List<String> resources = List.of(event.entity(), event.other());
        List<Position> at = List.of(mover.position(), other.position());
        return WorldJson.MODEL.toObject(new ContactBody(resources, at, reach));
    }
}
