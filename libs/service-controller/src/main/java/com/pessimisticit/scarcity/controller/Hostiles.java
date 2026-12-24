package com.pessimisticit.scarcity.controller;

import com.pessimisticit.scarcity.controller.Choice.Situation;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Factions;
import com.pessimisticit.scarcity.world.model.Mob;
import com.pessimisticit.scarcity.world.model.Npc;
import com.pessimisticit.scarcity.world.model.Player;
import java.util.Comparator;
import java.util.Optional;

/** Whom the entity whose {@code turn} it is fights: what every service that plays fighting creatures shares. */
public record Hostiles(Situation turn) {

    /**
     * The nearest creature sent with the turn that the entity is hostile to under the game's faction relations
     * ({@link Factions#hostile}: one of its {@code foes}, or of a side its faction attacks on sight), ties broken by
     * id. A creature is a mob, an npc or a player that is damageable and has a radius, so something a {@code strike}
     * can hurt; never a fixed entity.
     */
    public Optional<Entity> nearest() {
        Entity self = turn.entity();
        return turn.areaView().entities().values().stream()
                .filter(entity -> !entity.id().equals(self.id()) && creature(entity)
                        && Factions.hostile(turn.factions(), self, entity))
                .min(Comparator.comparingDouble((Entity entity) -> entity.position().distanceTo(self.position()))
                        .thenComparing(Entity::id));
    }

    private static boolean creature(Entity entity) {
        boolean living = entity instanceof Mob || entity instanceof Npc || entity instanceof Player;
        return living && entity.damageable() && entity.radius() != null;
    }
}
