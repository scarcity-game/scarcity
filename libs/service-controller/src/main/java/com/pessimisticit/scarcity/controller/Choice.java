package com.pessimisticit.scarcity.controller;

import com.pessimisticit.scarcity.world.model.ActionSpec;
import com.pessimisticit.scarcity.world.model.Area;
import com.pessimisticit.scarcity.world.model.Cell;
import com.pessimisticit.scarcity.world.model.Draws;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Factions;
import com.pessimisticit.scarcity.world.model.Memory;
import com.pessimisticit.scarcity.world.model.Mind;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.TurnRequest;
import com.pessimisticit.scarcity.world.model.rules.AreaView;
import com.pessimisticit.scarcity.world.model.rules.Contacts;
import com.pessimisticit.scarcity.world.model.rules.Motion;
import com.pessimisticit.scarcity.world.model.rules.Step;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.random.RandomGenerator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * One thing a controller may decide to do. Every turn, {@link Player} asks each choice the entity
 * may take for a plan first, and the {@link Chooser} draws by weight only among the choices whose
 * plan is feasible: one that world should accept now. A choice works out its params from the
 * game state, as a player would.
 */
public interface Choice {

    /** The key of its weight in {@code controller.weights}, and its name in {@code reported.choices}. */
    String name();

    /**
     * What it would do for the entity now: a feasible plan, or {@link Plan#none} with why not
     * (the stairs are out of reach, no clear step was found). A choice found infeasible is left out
     * of this turn's draw only; it is asked again on the next turn.
     */
    Plan plan(Situation situation);

    /**
     * The turn as the entity sees it: the turn, the entity as world holds it now, every entity in
     * its area it is told of (read once per turn, the entity itself included as it is now), the faction
     * relations it plays by (docs/creatures.md, "Factions"), and what it remembers (docs/actions.md,
     * "Memory"). There is nothing else: in endpoint mode
     * a service never calls world, so a choice works from this alone.
     *
     * <p>Every movement choice finds its { step} here, one that world will let run to its end, before the
     * choice is drawn (#316). A step is clear when, as the area is this turn, the mover meets nothing before it
     * arrives ({@link Contacts#first}, with everything else standing still, as world checks it). A step that would
     * be interrupted at once is one world refuses; one interrupted later is accepted but goes less far than
     * planned, so neither counts.
     */
    record Situation(TurnFrame turnFrame, Entity entity, AreaView areaView, Factions factions,
            Memory memory) {

        /** How many headings {@link #anyClearStep} draws before it gives up. */
        public static final int HEADING_TRIES = 10;

        private static final Logger LOG = LoggerFactory.getLogger(TurnEndpoint.class);

        /** With nothing remembered. */
        public Situation(TurnFrame turnFrame, Entity entity, AreaView areaView, Factions factions) {
            this(turnFrame, entity, areaView, factions, Memory.NONE);
        }

        /** A turn told over the socket, which carries no game: the standard relations. */
        public Situation(TurnFrame turnFrame, Entity entity, AreaView areaView) {
            this(turnFrame, entity, areaView, Factions.standard());
        }

        /**
         * A turn told over the socket, from what world holds of its area now: the entity itself as just read, each wall
         * resolved against its cell. Planning reads only the entities and cells, so the area's own state isn't there.
         */
        static Situation of(TurnFrame turnFrame, Entity self, List<Entity> others, List<Cell> areaCells) {
            Map<String, Entity> entities = new LinkedHashMap<>();
            others.forEach(entity -> entities.put(entity.id(), entity));
            entities.put(self.id(), self);
            Map<String, Cell> cells = new LinkedHashMap<>();
            areaCells.forEach(cell -> cells.put(cell.id(), cell));
            Area area = new Area(turnFrame.area(), turnFrame.since());
            return new Situation(turnFrame, self, AreaView.of(turnFrame.area(), area, entities, cells));
        }

        /**
         * The turn as the entity sees it, from the request alone: the entity itself with what it carries, the others in
         * range, each wall resolved against its cell. A wall whose cell isn't among the cells is dropped,
         * not an error: the view is then without it. The entity's own cell must be there.
         */
        static Situation of(TurnRequest request) {
            Map<String, Cell> cells = new LinkedHashMap<>();
            request.cells().forEach(cell -> cells.put(cell.id(), cell));
            Map<String, Entity> entities = new LinkedHashMap<>();
            for (Entity other : request.entities()) {
                if (other.cell() != null && !cells.containsKey(other.cell())) {
                    LOG.debug("{} names {}, which isn't among the cells sent; dropped", other.id(), other.cell());
                    continue;
                }
                entities.put(other.id(), other);
            }
            entities.put(request.self().id(), request.self());
            Area area = new Area(request.area(), request.since()).withPassage(request.passage());
            AreaView view = AreaView.of(request.area(), area, entities, cells)
                    .holding(request.self(), request.items());
            TurnFrame frame = new TurnFrame(request.area(), request.entity(), request.version(), request.since());
            return new Situation(frame, request.self(), view, request.factions(), request.memory());
        }

        /** What the entity has in mind; with nothing yet, that it hunts from now on. */
        public Mind mind() {
            return memory.mind() == null ? new Mind(Mind.Mode.HUNT, turnFrame.since(), null, null) : memory.mind();
        }

        /** The same turn, with {@code mind} in mind; null: nothing. */
        public Situation minding(Mind mind) {
            return mind == memory.mind() ? this
                    : new Situation(turnFrame, entity, areaView, factions, memory.withMind(mind));
        }

        /** Whether a step of the entity from where it is to {@code to} meets nothing before it ends. */
        public boolean clearStep(Position to) {
            Position from = entity.position();
            double distance = from.distanceTo(to);
            if (entity.speed() == null || distance == 0.0) {
                return false;
            }
            double speed = entity.speed();
            Motion motion = new Motion(from.vectorTo(to).times(speed).over(distance));
            double duration = distance / speed;
            return new Contacts(areaView).first(entity.id(), motion).time() >= duration - Contacts.TOUCH;
        }

        /**
         * A clear step of {@code distance} along a heading drawn uniformly from {@code [0, 2π)}: up to
         * {@link #HEADING_TRIES} draws, the last of them the one taken. Not feasible when none of them is clear.
         */
        public Plan anyClearStep(RandomGenerator rng, double distance) {
            for (int i = 1; i <= HEADING_TRIES; i++) {
                Position to = entity.position().toward(new Draws(rng).uniform(0.0, 2 * Math.PI).value(), distance);
                if (clearStep(to)) {
                    return Plan.of(Step.INSTANCE.spec(new Step.Params(to)));
                }
            }
            return Plan.none("no clear step in " + HEADING_TRIES + " headings");
        }
    }

    /**
     * What a choice decided: the action ({@code null}: not feasible now, and {@code reason} says
     * why). The draws it made to plan it are not reported. {@code mind} is what to keep in mind for the entity if it
     * is the one taken, sent back with its next turn (docs/actions.md, "Memory"); null leaves what there is. Only an
     * intelligence service (endpoint mode) has one. {@code worth}, above 0, is how good it is this turn against the
     * other choices' plans: its choice's weight times that is what the draw goes by.
     */
    record Plan(ActionSpec actionSpec, String reason, Mind mind, double worth) {
        public Plan {
            if (actionSpec == null) {
                Objects.requireNonNull(reason, "reason");
            }
        }

        /** A feasible plan, worth 1. */
        public static Plan of(ActionSpec actionSpec) {
            return new Plan(Objects.requireNonNull(actionSpec, "actionSpec"), null, null, 1.0);
        }

        /** The same plan, keeping {@code newMind} in mind. */
        public Plan withMind(Mind newMind) {
            return new Plan(actionSpec, reason, newMind, worth);
        }

        /** The same plan, worth {@code newWorth}. */
        public Plan withWorth(double newWorth) {
            return new Plan(actionSpec, reason, mind, newWorth);
        }

        /** Not feasible now. */
        public static Plan none(String reason) {
            return new Plan(null, reason, null, 1.0);
        }

        /** Whether world should accept it now. */
        public boolean feasible() {
            return actionSpec != null;
        }
    }
}
