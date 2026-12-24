package com.pessimisticit.scarcity.hunting;

import com.pessimisticit.scarcity.combat.Strike;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Position;

/** Where {@code self} stands to strike {@code target}. */
record Stand(Entity self, Entity target) {

    /**
     * The point on the line from the target to {@code self} where the gap between them is half {@code self}'s reach: in
     * reach, with room for the target to move a little.
     */
    Position point() {
        Position from = target.position();
        Position to = self.position();
        double distance = from.distanceTo(to);
        double stand = self.radius() + target.radius() + Strike.reach(self) / 2;
        if (distance == 0.0) {
            return new Position(from.x() + stand, from.y());
        }
        return new Position(from.x() + (to.x() - from.x()) * stand / distance,
                from.y() + (to.y() - from.y()) * stand / distance);
    }
}
