package com.pessimisticit.scarcity.world.model;

import com.fasterxml.jackson.annotation.JsonAutoDetect;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonPropertyOrder;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import tools.jackson.databind.annotation.JsonDeserialize;

/**
 * A resource: {@code game ⊃ area ⊃ entity ⊃ item} (docs/resources.md). The
 * JSON is flat: the base keys here, then the class's own. {@code resourceKind}
 * (and, for an entity, {@code entityKind} and {@code prototype}) pick the Java
 * class on read ({@link ResourceDeserializer}); nothing else looks at them.
 *
 * <p>A resource is immutable: {@code with…} returns a copy. Fields are
 * checked by {@link #validate()}, which the constructors and the reader call.
 * {@code id} and {@code version} are null on a resource that isn't stored
 * yet (a prototype, an entity an advance creates); {@code children} is null
 * when the list is unknown or unchanged, and the store fills it on read.
 * A paged listing gives a game or an area {@code childCounts} (how many
 * children of each kind) in place of {@code children} (docs/resources.md,
 * "Generic resource API"); it is null otherwise.
 * {@code remembered} is only on a resource in a player's view that is out of sight, as it was last seen
 * (docs/resources.md, "What a player sees"); the resource itself never has it.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
@JsonDeserialize(using = ResourceDeserializer.class)
@JsonAutoDetect(fieldVisibility = JsonAutoDetect.Visibility.ANY,
        getterVisibility = JsonAutoDetect.Visibility.NONE,
        isGetterVisibility = JsonAutoDetect.Visibility.NONE,
        setterVisibility = JsonAutoDetect.Visibility.NONE,
        creatorVisibility = JsonAutoDetect.Visibility.NONE)
@JsonPropertyOrder({
        "resourceKind", "entityKind", "prototype", "id", "version", "children", "childCounts", "remembered"})
public abstract class Resource implements Cloneable {

    private String id;
    private Long version;
    private List<String> children;
    private Map<String, Integer> childCounts;
    private Boolean remembered;

    /** For Jackson; the reader validates. */
    protected Resource() {
    }

    @JsonProperty("resourceKind")
    public abstract ResourceKind resourceKind();

    /** The id; null if the resource isn't stored yet. */
    public String id() {
        return id;
    }

    /** The version; throws if the resource isn't stored yet. */
    public long version() {
        if (version == null) {
            throw new IllegalStateException("version: not stored yet");
        }
        return version;
    }

    /** The ids of the resources inside; null if the list is unknown or unchanged. */
    public List<String> children() {
        return children;
    }

    /**
     * How many resources of each kind (by {@code resourceKind}) are inside, when a listing gave the counts in
     * place of {@link #children()}; else null.
     */
    public Map<String, Integer> childCounts() {
        return childCounts;
    }

    /** Whether this is how a player last saw it, now out of sight. */
    public final boolean remembered() {
        return Boolean.TRUE.equals(remembered);
    }

    public final boolean stored() {
        return id != null && version != null;
    }

    /** A copy with this id (checked against the kind's prefix); the caller's type is the resource's own. */
    public final <T extends Resource> T withId(String newId) {
        Resource copy = copy();
        copy.id = resourceKind().requireId(newId);
        return self(copy);
    }

    public final <T extends Resource> T withVersion(long newVersion) {
        Resource copy = copy();
        copy.version = newVersion;
        copy.validate();
        return self(copy);
    }

    /** A copy with these children; null makes them unknown or unchanged. */
    public final <T extends Resource> T withChildren(List<String> newChildren) {
        Resource copy = copy();
        copy.children = newChildren == null ? null : List.copyOf(newChildren);
        return self(copy);
    }

    /** A copy that is only remembered, or that is in sight. */
    public final <T extends Resource> T withRemembered(boolean outOfSight) {
        Resource copy = copy();
        copy.remembered = outOfSight ? Boolean.TRUE : null;
        return self(copy);
    }

    /** A copy with no id, version, children or counts: what it is, as the template of a new resource. */
    public final <T extends Resource> T unstored() {
        Resource copy = copy();
        copy.id = null;
        copy.version = null;
        copy.children = null;
        copy.childCounts = null;
        return self(copy);
    }

    /** A copy with no {@code children} and these {@code childCounts}, as a listing gives a game or an area. */
    public final <T extends Resource> T withChildCounts(Map<String, Integer> counts) {
        Resource copy = copy();
        copy.children = null;
        copy.childCounts = new TreeMap<>(counts);
        copy.validate();
        return self(copy);
    }

    /**
     * Throws {@link IllegalArgumentException} (with the key first in the
     * message) if a field is wrong; subclasses add their own checks.
     */
    protected void validate() {
        if (id != null) {
            resourceKind().requireId(id);
        }
        if (version != null && version < 1) {
            throw new IllegalArgumentException("version: must be >= 1, got " + version);
        }
        if (children != null) {
            children = List.copyOf(children);
            children.forEach(child -> Check.of("children").text(child));
        }
        if (childCounts != null) {
            childCounts = Collections.unmodifiableSortedMap(new TreeMap<>(childCounts));
            childCounts.forEach((kind, count) -> {
                ResourceKind.of(kind);
                if (count == null || count < 1) {
                    throw new IllegalArgumentException("childCounts: " + kind + " must be >= 1, got " + count);
                }
            });
        }
    }

    /** Throws if the resource lacks what the store needs: an id and a version. */
    public Resource requireStored() {
        Check.of("id").required(id);
        Check.of("version").required(version);
        return this;
    }

    @SuppressWarnings("unchecked")
    private static <T extends Resource> T self(Resource copy) {
        return (T) copy;
    }

    /**
     * A shallow copy; fields are immutable values, so it is safe. Callers set fields on it, then {@link #validate()}.
     */
    @SuppressWarnings("unchecked")
    protected final <T extends Resource> T copy() {
        try {
            return (T) super.clone();
        } catch (CloneNotSupportedException e) {
            throw new IllegalStateException(e);
        }
    }

    @Override
    public final boolean equals(Object other) {
        return this == other || other instanceof Resource that
                && getClass() == that.getClass() && WorldJson.MODEL.toJson(this).equals(WorldJson.MODEL.toJson(that));
    }

    @Override
    public final int hashCode() {
        return WorldJson.MODEL.toJson(this).hashCode();
    }

    @Override
    public final String toString() {
        return WorldJson.MODEL.toJson(this);
    }
}
