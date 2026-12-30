package com.pessimisticit.scarcity.world.play;

import com.pessimisticit.scarcity.world.model.ActionInProgress;
import com.pessimisticit.scarcity.world.model.Check;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.InvalidAction;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.Timing;
import com.pessimisticit.scarcity.world.model.rules.UpTo;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/** Where a walk goes (docs/actions.md, "Going somewhere"). */
sealed interface Goal {

    /** The way there as {@code walker} would walk it now. */
    Course course(Walker walker);

    /** Whether {@code walker} is there, or the goal is no more; empty while there is some way to go. */
    Optional<WalkEnd> reached(Walker walker);

    /** Whether the walk is only one step for {@code walker}. */
    boolean isOneStep(Walker walker);

    /** Whether it goes up to {@code creature}. */
    boolean isUpTo(String creature);

    /** A point somebody picked. */
    record Point(Position picked) implements Goal {

        @Override
        public Course course(Walker walker) {
            return reached(walker).map(Course::over).orElseGet(() -> walker.way(picked)
                    .map(legs -> legs.isEmpty() ? Course.over(WalkEnd.ARRIVED) : Course.along(legs))
                    .orElseGet(() -> Course.over(WalkEnd.NO_WAY)));
        }

        @Override
        public Optional<WalkEnd> reached(Walker walker) {
            return walker.footing(picked).filter(stand -> stand.distanceTo(walker.position()) <= Walker.ROUNDING)
                    .map(_ -> WalkEnd.ARRIVED);
        }

        /** With a mob in sight, whatever it does next matters more than the point. */
        @Override
        public boolean isOneStep(Walker walker) {
            return !walker.mobsInSight().isEmpty();
        }

        @Override
        public boolean isUpTo(String creature) {
            return false;
        }
    }

    /** To whatever of {@code loot} the player knows of, the shortest way first, until there is no more. */
    record Collect(Loot loot) implements Goal {

        /** How many of the nearest stashes, as the crow flies, a way is looked for to. */
        private static final int TRIED = 8;

        public Collect {
            if (loot.kinds().isEmpty()) {
                throw new IllegalArgumentException("pickUp: what is to be collected?");
            }
        }

        @Override
        public Course course(Walker walker) {
            List<Entity> stashes = loot.stashes(walker);
            if (stashes.isEmpty()) {
                return Course.over(WalkEnd.NOTHING_LEFT);
            }
            return stashes.stream().limit(TRIED).map(Entity::position).map(walker::way).flatMap(Optional::stream)
                    .filter(legs -> !legs.isEmpty()).min(Comparator.comparingDouble(walker::length))
                    .map(Course::along).orElseGet(() -> Course.over(WalkEnd.NO_WAY));
        }

        @Override
        public Optional<WalkEnd> reached(Walker walker) {
            return Optional.empty();
        }

        @Override
        public boolean isOneStep(Walker walker) {
            return !walker.mobsInSight().isEmpty();
        }

        @Override
        public boolean isUpTo(String creature) {
            return false;
        }
    }

    /** Up to a creature, or where the player last saw it. */
    record Creature(String id, Distance distance) implements Goal {

        public Creature {
            Check.of("to").text(id);
            Check.of("distance").required(distance);
        }

        @Override
        public Course course(Walker walker) {
            Optional<WalkEnd> over = reached(walker);
            if (over.isPresent()) {
                return Course.over(over.get());
            }
            Entity target = walker.shown().peek(id);
            return walker.wayInto(target).map(legs -> upTo(walker, target, legs))
                    .orElseGet(() -> Course.over(WalkEnd.NO_WAY));
        }

        /**
         * A creature on the move is walked toward past where it is near enough now, and the step ends when it is: cut
         * there, the steps after one that walks away would get ever smaller. One that is only remembered may be
         * anywhere, so no step ends for it.
         */
        private Course upTo(Walker walker, Entity target, List<Position> legs) {
            if (legs.isEmpty()) {
                return Course.over(WalkEnd.BLOCKED);
            }
            double gap = distance.of(walker).gap();
            List<Position> cut = new Approach(walker, target, gap).cut(legs);
            return target.remembered() ? Course.along(cut)
                    : new Course(cut, null, (isMoving(target) ? legs : cut).getFirst(), new UpTo(id, gap));
        }

        private static boolean isMoving(Entity target) {
            ActionInProgress action = target.actionInProgress();
            return action != null && action.timing() == Timing.CHANNEL;
        }

        /**
         * Whether {@code walker} is near enough, with no wall between.
         *
         * @throws InvalidAction if nobody can go up to it
         */
        @Override
        public Optional<WalkEnd> reached(Walker walker) {
            if (id.equals(walker.id())) {
                throw new InvalidAction("to: an entity can't go up to itself");
            }
            double enough = distance.of(walker).enough();
            if (!walker.shown().exists(id)) {
                return Optional.of(WalkEnd.GONE);
            }
            Entity target = walker.shown().peek(id);
            if (target.radius() == null || target.position() == null) {
                throw new InvalidAction("to: " + id + " has no radius; only a circle can be gone up to");
            }
            if (walker.gapTo(target) > enough || walker.wallBetween(walker.position(), target).isPresent()) {
                return Optional.empty();
            }
            return Optional.of(target.remembered() ? WalkEnd.OUT_OF_SIGHT : WalkEnd.ARRIVED);
        }

        @Override
        public boolean isOneStep(Walker walker) {
            return false;
        }

        @Override
        public boolean isUpTo(String creature) {
            return id.equals(creature);
        }
    }
}
