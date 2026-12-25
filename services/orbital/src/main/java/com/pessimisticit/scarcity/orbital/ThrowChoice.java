package com.pessimisticit.scarcity.orbital;

import com.pessimisticit.scarcity.combat.Throw;
import com.pessimisticit.scarcity.controller.Choice;
import com.pessimisticit.scarcity.orbital.OrbitalProperties.ThrowSettings;
import com.pessimisticit.scarcity.world.model.Entity;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;


/**
 * {@code throw} what the thrower carries, the stack of pebbles an orbiter is made with, at the nearest entity of the
 * target prototype in its area (the pillar of an orbiter game, #576). Not feasible when there is no such entity, or
 * the last pebble is thrown.
 */
@Component
public final class ThrowChoice implements Choice {

    private final String targetPrototype;

    @Autowired
    public ThrowChoice(OrbitalProperties orbitalProperties) {
        this(orbitalProperties.throwSettings());
    }

    ThrowChoice(ThrowSettings throwSettings) {
        this.targetPrototype = throwSettings.targetPrototype();
    }

    @Override
    public String name() {
        return Throw.NAME;
    }

    @Override
    public Plan plan(Situation situation) {
        Entity self = situation.entity();
        List<String> carried = self.children();
        if (carried == null || carried.isEmpty()) {
            return Plan.none("nothing left to throw");
        }
        Optional<Entity> nearest = situation.areaView().entities().values().stream()
                .filter(entity -> targetPrototype.equals(entity.prototype()) && !entity.id().equals(self.id()))
                .min(Comparator.comparingDouble(entity -> entity.position().distanceTo(self.position())));
        if (nearest.isEmpty()) {
            return Plan.none("no " + targetPrototype + " in " + situation.turnFrame().area());
        }
        return Plan.of(Throw.specFor(carried.getFirst(), nearest.get().id()));
    }
}
