package com.pessimisticit.scarcity.world.model;

import com.pessimisticit.scarcity.world.model.mob.Mobs;
import com.pessimisticit.scarcity.world.model.mob.Species;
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
    private static final Map<String, Class<? extends Entity>> CLASSES = Map.of(
            Stairs.DOWN, Stairs.class,
            Stairs.UP, Stairs.class,
            Stash.PROTOTYPE, Stash.class,
            Placeholder.PROTOTYPE, Placeholder.class,
            Corpse.FRESH, Corpse.class,
            Corpse.ROTTEN, Corpse.class,
            Corpse.BONES, Corpse.class,
            Stain.BLOOD, Stain.class,
            Stain.DRIED, Stain.class,
            Stain.BLOODSTAIN, Stain.class);

    private static final Map<String, Entity> LOADED = new ConcurrentHashMap<>();

    private Prototypes() {
    }

    /** The class that reads an entity of this kind and prototype. */
    static Class<? extends Entity> classOf(EntityKind kind, String prototype) {
        Class<? extends Entity> own = prototype == null ? null : CLASSES.get(prototype);
        if (own != null) {
            return own;
        }
        return switch (kind) {
            case FIXED -> Fixed.class;
            case MOB -> prototype == null ? Mob.class
                    : Mobs.prototype(prototype).<Class<? extends Entity>>map(Species::getClass).orElse(Mob.class);
            case NPC -> Npc.class;
            case PLAYER -> Player.class;
        };
    }

    /**
     * The prototype's defaults: an entity with no id, version or position.
     *
     * @throws IllegalArgumentException if there is no such prototype
     */
    public static Entity get(String prototype) {
        Check.text(prototype, "prototype");
        return LOADED.computeIfAbsent(prototype,
                name -> Mobs.prototype(name).<Entity>map(species -> species).orElseGet(() -> load(name)));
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
        return Materials.get(entity.material()).make(entity);
    }

    private static Entity load(String prototype) {
        return derived(PrototypeFiles.read(Prototypes.class, "/prototypes/" + prototype + ".json",
                "prototype", prototype, Entity.class, Entity::prototype));
    }
}
