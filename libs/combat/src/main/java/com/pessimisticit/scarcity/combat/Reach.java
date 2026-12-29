package com.pessimisticit.scarcity.combat;

import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.InvalidAction;
import com.pessimisticit.scarcity.world.model.rules.AreaView;
import com.pessimisticit.scarcity.world.model.rules.Range;
import com.pessimisticit.scarcity.world.model.rules.RayCast;

/** A blow's reach from {@code striker} to {@code target}, as both stand. */
public record Reach(Entity striker, Entity target) {

    /** The gap between their circles' edges: centre distance minus both radii; negative when they overlap. */
    public double gap() {
        return striker.position().distanceTo(target.position()) - striker.radius() - target.radius();
    }

    /**
     * Whether the striker can strike the target from where it stands, as the start rules measure it: within its
     * {@link Arms#reach reach}, edge to edge, and no wall between them.
     */
    public boolean inReach(AreaView areaView) {
        return gap() <= new Arms(striker).reach()
                && new RayCast(areaView).wallBetween(striker, target, 0.0).isEmpty();
    }

    /** How far apart they are, for a blow of {@code metres}. */
    Range within(double metres) {
        return new Range(gap(), metres);
    }

    /**
     * Checks that a blow of {@code metres} gets from the striker to the target.
     *
     * @throws InvalidAction if it is further, edge to edge, or a wall is between them
     */
    void check(AreaView areaView, double metres) {
        double gap = gap();
        if (gap > metres) {
            throw new InvalidAction("target: " + target.id() + " is " + gap + " m away edge to edge, beyond reach "
                    + metres + " m");
        }
        new RayCast(areaView).wallBetween(striker, target, 0.0).ifPresent(wall -> {
            throw new InvalidAction("target: " + target.id() + " is behind " + wall);
        });
    }
}
