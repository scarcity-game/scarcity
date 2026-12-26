package com.pessimisticit.scarcity.hunting;

import com.pessimisticit.scarcity.combat.Arms;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.rules.AreaView;
import com.pessimisticit.scarcity.world.model.rules.RayCast;
import java.util.stream.DoubleStream;

/**
 * Where {@code self} stands to strike {@code target}: where the gap between them is half {@code self}'s reach, so in
 * reach, with room for the target to move a little.
 */
record Stand(Entity self, Entity target) {

    /** Where round its target it may stand: turns from the straight way there, nearest first. */
    private static final double[] TURNS = {0.0, Math.PI / 4, -Math.PI / 4, Math.PI / 2, -Math.PI / 2,
        3 * Math.PI / 4, -3 * Math.PI / 4, Math.PI};

    /** The first point, from the straight way there round, with no wall in the way of its body to the target. */
    Position clearOf(AreaView areaView) {
        double wallRadius = areaView.area().wallRadius(self);
        return DoubleStream.of(TURNS).mapToObj(this::point)
                .filter(point -> new RayCast(areaView)
                        .wallBetween(target, self.withPosition(point), wallRadius)
                        .isEmpty())
                .findFirst()
                .orElseGet(() -> point(0.0));
    }

    /** The point {@code turn} radians round the target from the line to {@code self}. */
    Position point(double turn) {
        Position from = target.position();
        Position to = self.position();
        double stand = self.radius() + target.radius() + new Arms(self).reach() / 2;
        double angle = turn + (from.equals(to) ? 0.0 : Math.atan2(to.y() - from.y(), to.x() - from.x()));
        return new Position(from.x() + stand * Math.cos(angle), from.y() + stand * Math.sin(angle));
    }
}
