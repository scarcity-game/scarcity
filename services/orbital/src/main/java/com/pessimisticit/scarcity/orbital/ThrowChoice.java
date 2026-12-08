package com.pessimisticit.scarcity.orbital;

import com.pessimisticit.scarcity.controller.Choice;
import com.pessimisticit.scarcity.orbital.OrbitalProperties.ThrowSettings;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.WorldJson;
import com.pessimisticit.scarcity.world.model.rules.Projectile;
import com.pessimisticit.scarcity.world.model.rules.Throw;
import java.util.Comparator;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;


/**
 * {@code throw} at the target's current position, as this turn's entities have it: the nearest entity of the
 * target prototype in the thrower's area (the pillar of an orbiter game, #576). Not feasible when there is none
 * (gone, or never there).
 */
@Component
public final class ThrowChoice implements Choice {

    private final String targetPrototype;
    private final double spread;
    private final double recovery;
    private final Projectile projectile;

    @Autowired
    public ThrowChoice(OrbitalProperties orbitalProperties) {
        this(orbitalProperties.throwSettings());
    }

    /** Reads the projectile now, so a bad one fails startup. */
    ThrowChoice(ThrowSettings throwSettings) {
        this.targetPrototype = throwSettings.targetPrototype();
        this.spread = throwSettings.spread();
        this.recovery = throwSettings.recovery();
        this.projectile = WorldJson.fromJson(WorldJson.fromJson(throwSettings.projectile(), JsonNode.class),
                Projectile.class, "orbital.throw.projectile");
    }

    @Override
    public String name() {
        return Throw.NAME;
    }

    @Override
    public Plan plan(Situation situation) {
        Entity self = situation.entity();
        Optional<Entity> nearest = situation.areaView().entities().values().stream()
                .filter(entity -> targetPrototype.equals(entity.prototype()) && !entity.id().equals(self.id()))
                .min(Comparator.comparingDouble(entity -> entity.position().distanceTo(self.position())));
        if (nearest.isEmpty()) {
            return Plan.none("no " + targetPrototype + " in " + situation.turnFrame().area());
        }
        Entity at = nearest.get();
        return Plan.of(Throw.specFor(new Throw.Params(at.position(), spread, recovery, projectile)));
    }
}
