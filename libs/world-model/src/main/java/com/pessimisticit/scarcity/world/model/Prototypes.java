package com.pessimisticit.scarcity.world.model;

import com.pessimisticit.scarcity.world.model.mob.Mobs;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Entity prototypes: a name ({@code statue}, {@code stairs-down}, {@code goblin}) and the defaults of that kind of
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
            Map.entry(Scenery.WALL_TORCH, Scenery.class),
            Map.entry(Scenery.CANDLES, Scenery.class),
            Map.entry(Scenery.GLOWING_OOZE, Scenery.class),
            Map.entry(Scenery.LANTERN, Scenery.class),
            Map.entry(Scenery.GLOW_WORMS, Scenery.class),
            Map.entry(Scenery.SKULL_CANDLE, Scenery.class),
            Map.entry(Scenery.WITCH_LIGHT, Scenery.class),
            Map.entry(Scenery.LICHEN, Scenery.class),
            Map.entry(Scenery.STATUE, Scenery.class),
            Map.entry(Scenery.GRAVESTONE, Scenery.class),
            Map.entry(Scenery.STALAGMITE, Scenery.class),
            Map.entry(Scenery.BRAZIER, Scenery.class),
            Map.entry(Scenery.BANNER, Scenery.class),
            Map.entry(Scenery.REEDS, Scenery.class),
            Map.entry(Scenery.TREE, Scenery.class),
            Map.entry(Scenery.GIANT_MUSHROOM, Scenery.class),
            Map.entry(Scenery.BOOKCASE, Scenery.class),
            Map.entry(Scenery.HOT_POOL, Scenery.class),
            Map.entry(Scenery.LAVA, Scenery.class),
            Map.entry(Scenery.ORE_CART, Scenery.class),
            Map.entry(Scenery.SARCOPHAGUS, Scenery.class),
            Map.entry(Scenery.FLOOR_STAIN, Scenery.class),
            Map.entry(Scenery.MOULD, Scenery.class),
            Map.entry(Scenery.SCORCH, Scenery.class),
            Map.entry(Scenery.SCUFFS, Scenery.class),
            Map.entry(Scenery.FLOOR_CRACK, Scenery.class),
            Map.entry(Scenery.WEEDS, Scenery.class),
            Map.entry(Scenery.FERN, Scenery.class),
            Map.entry(Scenery.PUDDLE, Scenery.class),
            Map.entry(Scenery.PEBBLES, Scenery.class),
            Map.entry(Scenery.GARGOYLE, Scenery.class),
            Map.entry(Scenery.WALL_ALTAR, Scenery.class),
            Map.entry(Scenery.WALL_CRACK, Scenery.class),
            Map.entry(Scenery.DAMP, Scenery.class),
            Map.entry(Scenery.IVY, Scenery.class),
            Map.entry(Scenery.ALTAR, Scenery.class),
            Map.entry(Scenery.BUNK, Scenery.class),
            Map.entry(Scenery.WEAPON_RACK, Scenery.class),
            Map.entry(Scenery.BARREL, Scenery.class),
            Map.entry(Scenery.CRATE, Scenery.class),
            Map.entry(Scenery.TABLE, Scenery.class),
            Map.entry(Scenery.TAPESTRY, Scenery.class),
            Map.entry(Scenery.CANDLE_STAND, Scenery.class),
            Map.entry(Scenery.STANDARD, Scenery.class),
            Map.entry(Scenery.OFFERING_BOWL, Scenery.class),
            Map.entry(Scenery.KNEELING_STONE, Scenery.class));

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
     * A prototype with a {@code material}, a shape and no {@code mass} (a {@code statue}) weighs what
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
        Entity entity = WorldJson.MODEL.findResource("/prototypes/" + prototype + ".json", Entity.class)
                .orElseThrow(() -> new IllegalArgumentException(
                        "prototype: unknown prototype '" + prototype + "'"));
        if (!prototype.equals(entity.prototype())) {
            throw new IllegalStateException("prototype file " + prototype + ".json says " + entity.prototype());
        }
        return derived(entity);
    }
}
