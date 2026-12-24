package com.pessimisticit.scarcity.predator;

import com.pessimisticit.scarcity.controller.Choice.Situation;
import com.pessimisticit.scarcity.world.model.Cell;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.LastSeen;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.Shape;
import com.pessimisticit.scarcity.world.model.rules.Sight;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;

/**
 * Where a beast can hide from its {@code threats}, the places where it sees its foes or last saw them, behind the
 * {@code walls} it knows.
 */
record Cover(Entity self, List<Position> threats, List<Cell> floor, List<Shape.Polygon> walls) {

    /** Its cover from the foes it sees or remembers on {@code turn}. */
    Cover(Situation turn) {
        this(turn.entity(), turn.memory().lastSeen().stream().map(LastSeen::position).toList(),
                turn.areaView().cells().values().stream().filter(cell -> cell.kind().open()).toList(),
                turn.areaView().entities().values().stream().filter(entity -> !entity.overlap()).map(Entity::shape)
                        .filter(Shape.Polygon.class::isInstance).map(Shape.Polygon.class::cast).toList());
    }

    /** Whether no threat has a clear line to {@code place}. */
    boolean hides(Position place) {
        return threats.stream().noneMatch(threat ->
                new Sight(self.withPosition(threat), Double.MAX_VALUE, walls).sees(place));
    }

    /** The hidden places it fits in and would reach before any threat, nearest first. */
    Stream<Position> places() {
        return floor.stream()
                .filter(cell -> cell.clearance() >= self.radius())
                .map(Cell::position)
                .filter(place -> self.position().distanceTo(place) < nearestThreat(place))
                .sorted(Comparator.comparingDouble((Position place) -> self.position().distanceTo(place)))
                .filter(this::hides);
    }

    /** Metres from {@code place} to the nearest threat; infinity with none. */
    double nearestThreat(Position place) {
        return threats.stream().mapToDouble(place::distanceTo).min().orElse(Double.POSITIVE_INFINITY);
    }
}
