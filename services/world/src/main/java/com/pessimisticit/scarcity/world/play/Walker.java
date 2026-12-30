package com.pessimisticit.scarcity.world.play;

import com.pessimisticit.scarcity.pathfinding.Footing;
import com.pessimisticit.scarcity.pathfinding.Pathfinder;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.InvalidAction;
import com.pessimisticit.scarcity.world.model.Mob;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.rules.Actor;
import com.pessimisticit.scarcity.world.model.rules.AreaView;
import com.pessimisticit.scarcity.world.model.rules.RayCast;
import com.pessimisticit.scarcity.world.model.rules.Sight;
import com.pessimisticit.scarcity.world.model.rules.Step;
import com.pessimisticit.scarcity.world.model.rules.UpTo;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * The entity {@code id} on its way through the area as the player is {@code shown} it, never the true one: a way round
 * a wall or a creature nobody has seen would tell of it (docs/resources.md, "What a player sees").
 */
record Walker(AreaView shown, String id) {

    /** The most seconds of game time one step takes: how long a mob may be in sight before the walk ends for it. */
    static final double STEP_SECONDS = 1.0;

    /** Two places this near, in metres, are one: rounding. */
    static final double ROUNDING = 1e-6;

    /**
     * {@code id} in {@code shown}, if it can walk at all.
     *
     * @throws InvalidAction if it can't
     */
    static Walker of(AreaView shown, String id) {
        Entity entity = shown.peek(id);
        if (entity.speed() == null) {
            throw new InvalidAction("speed: the entity has none, so it can't step");
        }
        return new Walker(shown, id);
    }

    Entity entity() {
        return shown.peek(id);
    }

    Position position() {
        return entity().position();
    }

    /** The end of each leg of its way to {@code place}, moved off a wall it is too near; empty when none is known. */
    Optional<List<Position>> way(Position place) {
        return way(place, shown);
    }

    /** The same, to the middle of {@code target}, which isn't in its own way. */
    Optional<List<Position>> wayInto(Entity target) {
        Map<String, Entity> others = new HashMap<>(shown.entities());
        others.remove(target.id());
        return way(target.position(), AreaView.of(shown.areaId(), shown.area(), others, shown.cells()));
    }

    private Optional<List<Position>> way(Position place, AreaView among) {
        return footing(place).flatMap(stand -> new Pathfinder(among, id).path(stand))
                .map(legs -> legs.stream().dropWhile(position()::equals).toList());
    }

    /** How long the way along {@code legs} is, in metres. */
    double length(List<Position> legs) {
        double length = 0.0;
        Position at = position();
        for (Position end : legs) {
            length += at.distanceTo(end);
            at = end;
        }
        return length;
    }

    /** Where it stands for {@code place}; empty when that is no floor the player knows. */
    Optional<Position> footing(Position place) {
        return new Footing(shown, id).at(place);
    }

    /** From its edge to that of {@code target}, in metres; negative when they overlap. */
    double gapTo(Entity target) {
        return position().distanceTo(target.position()) - radius() - target.radius();
    }

    double radius() {
        return entity().radius() == null ? 0.0 : entity().radius();
    }

    /** The first wall that would be between it and {@code target} if it stood at {@code place}. */
    Optional<Entity> wallBetween(Position place, Entity target) {
        return new RayCast(shown).wallBetween(entity().withPosition(place), target, 0.0).map(shown::peek);
    }

    /** The ids of the living mobs in its sight, nearest first; players and npcs don't count. */
    List<String> mobsInSight() {
        Sight sight = Sight.of(entity(), shown);
        return shown.entities().values().stream()
                .filter(other -> other instanceof Mob && other.hp() != null && other.position() != null)
                .filter(mob -> !mob.remembered() && !mob.id().equals(id) && sight.perceives(mob))
                .sorted(Comparator.comparingDouble(mob -> mob.position().distanceTo(position())))
                .map(Entity::id).toList();
    }

    /**
     * Its step straight toward {@code end}, for {@link #STEP_SECONDS} at most; empty when it can't even start one.
     *
     * @param upTo how near to whom it ends sooner; null: it doesn't
     */
    Optional<Step.Params> stepToward(Position end, UpTo upTo) {
        Actor self = new Actor(id, entity(), shown);
        double stride = Math.min(Step.INSTANCE.distanceIn(STEP_SECONDS, self), entity().stepLimit());
        Position to = position().distanceTo(end) <= stride ? end : position().toward(end, stride);
        Step.Params step = new Step.Params(to, upTo);
        try {
            Step.INSTANCE.validate(step, self);
            return Optional.of(step);
        } catch (InvalidAction e) {
            return Optional.empty();
        }
    }
}
