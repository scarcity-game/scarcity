package com.pessimisticit.scarcity.world.model;

import com.pessimisticit.scarcity.world.model.mob.Mobs;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Entity prototypes: a name ({@code pillar}, {@code stairs-down}, {@code goblin}) and the defaults of that kind of
 * entity, an entity without an {@code id}, a {@code version} or a {@code position}. A creature of the game is a mob
 * class ({@link Mobs}); every other prototype is a flat entity JSON in {@code /prototypes/<name>.json}. Most of those
 * are only data. One that has keys of its own has a class, registered in {@link #CLASSES}; every other prototype
 * reads as its kind's class.
 */
public final class Prototypes {

    /** The classes of the prototypes that have one; the key is the prototype name. */
    private static final Map<String, Class<? extends Entity>> CLASSES = Map.ofEntries(
            Map.entry(Stairs.DOWN, Stairs.class),
            Map.entry(Stairs.UP, Stairs.class),
            Map.entry(Stash.PROTOTYPE, Stash.class),
            Map.entry(Placeholder.PROTOTYPE, Placeholder.class),
            Map.entry(Corpse.FRESH, Corpse.class),
            Map.entry(Corpse.ROTTEN, Corpse.class),
            Map.entry(Corpse.BONES, Corpse.class),
            Map.entry(Stain.BLOOD, Stain.class),
            Map.entry(Stain.DRIED, Stain.class),
            Map.entry(Stain.BLOODSTAIN, Stain.class),
            Map.entry(Scenery.WALL_LAMP, Scenery.class),
            Map.entry(Scenery.LICHEN, Scenery.class),
            Map.entry(Scenery.STATUE, Scenery.class),
            Map.entry(Scenery.GRAVESTONE, Scenery.class),
            Map.entry(Scenery.STALAGMITE, Scenery.class),
            Map.entry(Scenery.BRAZIER, Scenery.class),
            Map.entry(Scenery.BANNER, Scenery.class),
            Map.entry(Scenery.REEDS, Scenery.class));

    private static final Prototypes STANDARD = new Prototypes();

    private final Map<String, Entity> loaded;

    private Prototypes() {
        this.loaded = new ConcurrentHashMap<>();
    }

    /** The game's prototypes, each loaded on first use. */
    public static Prototypes standard() {
        return STANDARD;
    }

    /** The class of a prototype that has one of its own; null for any other. */
    static Class<? extends Entity> ownClass(String prototype) {
        return CLASSES.get(prototype);
    }

    /**
     * The prototype's defaults: an entity with no id, version or position.
     *
     * @throws IllegalArgumentException if there is no such prototype
     */
    public Entity get(String prototype) {
        Check.of("prototype").text(prototype);
        return loaded.computeIfAbsent(prototype,
                name -> Mobs.standard().prototype(name).<Entity>map(species -> species).orElseGet(() -> load(name)));
    }

    /**
     * A prototype with a {@code material}, a shape and no {@code mass} (the {@code pillar}) weighs what
     * that much of the material does, {@link Material#HEIGHT} tall: its mass is derived, not written.
     */
    private static Entity derived(Entity entity) {
        boolean shaped = entity.radius() != null || entity.polygon() != null;
        if (entity.material() == null || entity.mass() != null || !shaped) {
            return entity;
        }
        return Materials.standard().get(entity.material()).make(entity);
    }

    private static Entity load(String prototype) {
        if (!prototype.matches("[a-z][a-z0-9-]*")) {
            throw new IllegalArgumentException("prototype: not a prototype name: " + prototype);
        }
        try (InputStream in = Prototypes.class.getResourceAsStream("/prototypes/" + prototype + ".json")) {
            if (in == null) {
                throw new IllegalArgumentException("prototype: unknown prototype '" + prototype + "'");
            }
            Entity entity = WorldJson.MODEL.fromJson(new String(in.readAllBytes(), StandardCharsets.UTF_8),
                    Entity.class);
            if (!prototype.equals(entity.prototype())) {
                throw new IllegalStateException("prototype file " + prototype + ".json says " + entity.prototype());
            }
            return derived(entity);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
