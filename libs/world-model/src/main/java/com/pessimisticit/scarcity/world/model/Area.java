package com.pessimisticit.scarcity.world.model;

import com.fasterxml.jackson.annotation.JsonSetter;
import java.util.ArrayList;
import java.util.List;

/**
 * An {@code area}: a {@code name}, its {@code depth} (0 is the first floor; a larger depth is
 * further down; absent in JSON reads as 0 and is always written), its game
 * {@code time}, and whose turn it is (docs/actions.md, "Turns"): the
 * controlled idle entities by {@code since}, then entity id. The first is
 * {@code activeEntity}, the only one that may act; the rest are
 * {@code pending}. {@code activeEntity} is null (absent in JSON) when nobody
 * is; {@code pending} is never null, and absent in JSON reads as empty. Its
 * children are its entities. {@code passage} is the radius of the widest body its ways were made to let through; a
 * wider one passes walls as if it were that wide (docs/areas.md, "Too big for an area"). Absent: no body does.
 * {@code floor} is what its floor is made of, drawn when it was generated; absent for a hand-built one.
 * {@code branch} is the name of the branch of the dungeon it is in (docs/areas.md, "Wings"); absent for a hand-built
 * one, and on one of the main dungeon made before areas said.
 * It has no size: its walls are its edges
 * (docs/areas.md, "Walls"). The {@code width} and {@code height} that
 * areas stored before #298 have are ignored on read, and gone once it is
 * written again.
 */
@StoredResource
public final class Area extends Resource {

    private String name;
    private Double time;
    private Integer depth;
    private Turn activeEntity;
    private List<Turn> pending;
    private Double passage;
    private Floor floor;
    private String branch;

    /** For Jackson. */
    private Area() {
    }

    /** Read and dropped: an area stored before #298 has a width. */
    @JsonSetter("width")
    @SuppressWarnings("unused")
    private void storedWidth(double ignored) {
        // The walls are the area's edges now.
    }

    /** Read and dropped: an area stored before #298 has a height. */
    @JsonSetter("height")
    @SuppressWarnings("unused")
    private void storedHeight(double ignored) {
        // The walls are the area's edges now.
    }

    /** An area with no active entity, on the first floor. */
    public Area(String name, double time) {
        this(name, time, 0, null, List.of());
    }

    public Area(String name, double time, Integer depth,
            Turn activeEntity, List<Turn> pending) {
        this.name = name;
        this.time = time;
        this.depth = depth;
        this.activeEntity = activeEntity;
        this.pending = pending;
        validate();
    }

    @Override
    public ResourceKind resourceKind() {
        return ResourceKind.AREA;
    }

    public String name() {
        return name;
    }

    public double time() {
        return time;
    }

    public int depth() {
        return depth;
    }

    public Turn activeEntity() {
        return activeEntity;
    }

    public List<Turn> pending() {
        return pending;
    }

    /** The radius, in metres, of the widest body the area's ways were made for; null when it isn't known. */
    public Double passage() {
        return passage;
    }

    /** What its floor is made of; null when it wasn't generated with one. */
    public Floor floor() {
        return floor;
    }

    /** The name of the branch of the dungeon it is in; null when it wasn't said. */
    public String branch() {
        return branch;
    }

    @Override
    protected void validate() {
        super.validate();
        Check.of("name").text(name);
        Check.of("time").nonNegative(Check.of("time").required(time));
        depth = depth == null ? 0 : depth;
        if (depth < 0) {
            throw new IllegalArgumentException("depth: must not be negative, got " + depth);
        }
        pending = pending == null ? List.of() : List.copyOf(pending);
        if (activeEntity == null && !pending.isEmpty()) {
            throw new IllegalArgumentException("pending: nobody is active, so nobody is pending");
        }
        if (passage != null) {
            Check.of("passage").positive(passage);
        }
    }

    /**
     * How far {@code mover}'s centre keeps from walls and other fixed entities here: its radius, but at most the
     * {@link #passage} (docs/areas.md, "Too big for an area"); 0 with no radius.
     */
    public double wallRadius(Entity mover) {
        double radius = mover.radius() == null ? 0.0 : mover.radius();
        return passage == null ? radius : Math.min(radius, passage);
    }

    /** How far {@code mover}'s centre keeps from the shape of {@code other}: its radius, or its {@link #wallRadius}. */
    public double radiusBetween(Entity mover, Entity other) {
        double radius = mover.radius() == null ? 0.0 : mover.radius();
        return other instanceof Fixed ? wallRadius(mover) : radius;
    }

    public Area withPassage(Double radius) {
        Area copy = copy();
        copy.passage = radius;
        copy.validate();
        return copy;
    }

    public Area withFloor(Floor newFloor) {
        Area copy = copy();
        copy.floor = newFloor;
        copy.validate();
        return copy;
    }

    public Area withBranch(String name) {
        Area copy = copy();
        copy.branch = name;
        copy.validate();
        return copy;
    }

    public Area withTime(double newTime) {
        Area copy = copy();
        copy.time = newTime;
        copy.validate();
        return copy;
    }

    /** {@code queue} in order (by since, then id): its first is the active entity, the rest pending. */
    public Area withQueue(List<Turn> queue) {
        Area copy = copy();
        copy.activeEntity = queue.isEmpty() ? null : queue.getFirst();
        copy.pending = queue.isEmpty() ? List.of() : queue.subList(1, queue.size());
        copy.validate();
        return copy;
    }

    /** {@code activeEntity}, then {@code pending}. */
    public List<Turn> queue() {
        if (activeEntity == null) {
            return List.of();
        }
        List<Turn> all = new ArrayList<>();
        all.add(activeEntity);
        all.addAll(pending);
        return List.copyOf(all);
    }
}
