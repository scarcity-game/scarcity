package com.pessimisticit.scarcity.world.model;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.UUID;
import java.util.random.RandomGenerator;

/** A resource's {@code resourceKind} (docs/resources.md, "Glossary"). */
public enum ResourceKind {
    @JsonProperty("game") GAME("game"),
    @JsonProperty("area") AREA("area"),
    @JsonProperty("entity") ENTITY("entity"),
    @JsonProperty("item") ITEM("item"),
    @JsonProperty("cell") CELL("cell");

    private final String prefix;

    ResourceKind(String prefix) {
        this.prefix = prefix;
    }

    /** The kind whose prefix (and wire name) is {@code name}; throws IllegalArgumentException if none. */
    public static ResourceKind of(String name) {
        for (ResourceKind kind : values()) {
            if (kind.prefix.equals(name)) {
                return kind;
            }
        }
        throw new IllegalArgumentException("unknown resource type: " + name);
    }

    /** The id prefix: {@code area} for {@code area:<uuid>}. */
    public String prefix() {
        return prefix;
    }

    /**
     * The kind of a well-formed resource id: a kind's prefix, a colon, then a lowercase canonical UUID.
     *
     * @throws IllegalArgumentException if the prefix or the UUID is bad
     */
    public static ResourceKind ofId(String id) {
        Check.of("id").text(id);
        for (ResourceKind kind : values()) {
            if (kind.owns(id)) {
                return kind;
            }
        }
        throw new IllegalArgumentException("malformed resource id: " + id);
    }

    /** Whether {@code id} is a well-formed id of this kind. */
    public boolean owns(String id) {
        if (id == null || !id.startsWith(prefix + ":")) {
            return false;
        }
        String uuid = id.substring(prefix.length() + 1);
        try {
            return UUID.fromString(uuid).toString().equals(uuid);
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    /**
     * {@code id} if it is a well-formed id of this kind.
     *
     * @throws IllegalArgumentException if it isn't
     */
    public String requireId(String id) {
        Check.of("id").text(id);
        if (!owns(id)) {
            throw new IllegalArgumentException("id: not a well-formed " + prefix + " id: " + id);
        }
        return id;
    }

    /** A fresh id for a resource of this kind. */
    public String newId() {
        return prefix + ":" + UUID.randomUUID();
    }

    /**
     * An id for a resource of this kind drawn from {@code rng}: a version 4 UUID from two longs of
     * the generator, so a seeded generator makes the same ids (docs/action-types.md, "Effects").
     */
    public String newId(RandomGenerator rng) {
        long msb = (rng.nextLong() & ~0xF000L) | 0x4000L;
        long lsb = (rng.nextLong() & 0x3FFFFFFFFFFFFFFFL) | 0x8000000000000000L;
        return prefix + ":" + new UUID(msb, lsb);
    }
}
