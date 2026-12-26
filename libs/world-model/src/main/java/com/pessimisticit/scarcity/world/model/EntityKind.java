package com.pessimisticit.scarcity.world.model;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.pessimisticit.scarcity.world.model.mob.Mobs;
import com.pessimisticit.scarcity.world.model.mob.Species;

/** An entity's {@code entityKind} (docs/resources.md, "Glossary"). */
public enum EntityKind {
    /** Doesn't move: a pillar, stairs. */
    @JsonProperty("fixed") FIXED,
    /** A character. */
    @JsonProperty("player") PLAYER,
    /** A scripted character played by a service, in the same turn queue as players. */
    @JsonProperty("npc") NPC,
    /** A creature or a thing that moves, controlled by a service or by its behaviour. */
    @JsonProperty("mob") MOB;

    /** The class that reads an entity of this kind and prototype. */
    Class<? extends Entity> classOf(String prototype) {
        Class<? extends Entity> own = prototype == null ? null : Prototypes.ownClass(prototype);
        if (own != null) {
            return own;
        }
        return switch (this) {
            case FIXED -> Fixed.class;
            case MOB -> prototype == null ? Mob.class
                    : Mobs.standard().prototype(prototype).<Class<? extends Entity>>map(Species::getClass)
                    .orElse(Mob.class);
            case NPC -> Npc.class;
            case PLAYER -> Player.class;
        };
    }
}
