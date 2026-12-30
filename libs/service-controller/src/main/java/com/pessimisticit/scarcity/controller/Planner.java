package com.pessimisticit.scarcity.controller;

import com.pessimisticit.scarcity.controller.Chooser.Pick;
import com.pessimisticit.scarcity.world.model.ActionSpec;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.TurnAnswer;
import com.pessimisticit.scarcity.world.model.WorldJson;
import com.pessimisticit.scarcity.world.model.rules.Actor;
import com.pessimisticit.scarcity.world.model.rules.Wait;
import io.micrometer.observation.Observation;
import io.micrometer.observation.ObservationRegistry;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import tools.jackson.databind.node.ObjectNode;

/**
 * Plans a turn, with no I/O: every choice the entity may take ({@link Chooser#eligible}) plans,
 * one of the feasible ones is drawn by weight, and the result is the intent's body
 * ({@link TurnAnswer}: the action and {@code reported}, the choices drawn from). With nothing feasible,
 * or when the caller says the answer was refused ({@link #fallback}), the entity waits instead.
 * Shared by both modes: the socket's {@link Player} posts the answer, the endpoint returns it.
 * Given observations, each choice plans in a {@code <principal>.choice} observation (span
 * {@code <principal>.choice.<name>}, tag {@code choice}), so a trace shows what a turn's time went on.
 */
public final class Planner {

    private static final Logger LOG = LoggerFactory.getLogger(Planner.class);

    private final Chooser chooser;
    private final double fallbackWait;
    private final ObservationRegistry observations;
    private final String principal;

    /** A planner whose choices aren't observed. */
    public Planner(Chooser chooser, double fallbackWait) {
        this(chooser, fallbackWait, ObservationRegistry.NOOP, "planner");
    }

    public Planner(Chooser chooser, double fallbackWait, ObservationRegistry observations, String principal) {
        this.chooser = chooser;
        this.fallbackWait = fallbackWait;
        this.observations = observations;
        this.principal = principal;
    }

    /** How a turn is to be answered. */
    public enum Kind {
        /** A drawn choice's plan. */
        CHOSEN,
        /** No choice gave an intent, so the answer is a {@code wait} of the fallback duration. */
        FALLBACK,
        /** No choice gave an intent and the entity can't wait: there is no answer. */
        UNAVAILABLE
    }

    /**
     * What to answer. {@code choice} is the drawn one (null unless {@link Kind#CHOSEN}), {@code answer}
     * the intent's body (null if {@link Kind#UNAVAILABLE}).
     */
    public record Decision(Kind kind, Choice choice, TurnAnswer answer) {

        /** Whether the answer is a {@code wait}. */
        public boolean isWait() {
            return answer != null && Wait.INSTANCE.name().equals(answer.actionSpec().type());
        }
    }

    /** Plans {@code situation}'s turn for its entity. Draws from the seeded source; nothing is remembered. */
    public Decision decide(Choice.Situation situation) {
        Entity self = situation.entity();
        Map<Choice, Choice.Plan> plans = new LinkedHashMap<>();
        for (Choice choice : chooser.eligible(new Actor(self.id(), self, situation.areaView()).availableActions())) {
            plans.put(choice, plan(choice, situation));
        }
        Optional<Pick> pick = chooser.pick(plans);
        if (pick.isEmpty()) {
            LOG.debug("{} has no feasible choice among its actions {}", self.id(), self.actions());
            return fallback(self, "no feasible choice", considered(plans));
        }
        Choice.Plan plan = plans.get(pick.get().choice());
        return new Decision(Kind.CHOSEN, pick.get().choice(),
                new TurnAnswer(plan.actionSpec(), reported(pick.get(), plans), plan.mind()));
    }

    private Choice.Plan plan(Choice choice, Choice.Situation situation) {
        return Observation.createNotStarted(principal + ".choice", observations)
                .contextualName(principal + ".choice." + choice.name())
                .lowCardinalityKeyValue("choice", choice.name())
                .observe(() -> choice.plan(situation));
    }

    /**
     * A {@code wait} of {@code controller.fallback-wait}, so the turn passes to the next entity (turns
     * are strictly ordered, so an entity that does nothing stalls the whole area), and the entity
     * chooses afresh when it is up again; {@link Kind#UNAVAILABLE} when it can't wait. {@code considered}
     * (null: none) is what the choices planned, reported with it.
     */
    public Decision fallback(Entity self, String reason, ObjectNode considered) {
        if (!self.actions().contains(Wait.INSTANCE.name())) {
            return new Decision(Kind.UNAVAILABLE, null, null);
        }
        ActionSpec spec = Wait.INSTANCE.spec(new Wait.Params(fallbackWait));
        ObjectNode reported = WorldJson.MODEL.toObject(new FallbackReported(new Fallback(reason, fallbackWait)));
        if (considered != null) {
            reported.set("considered", considered);
        }
        return new Decision(Kind.FALLBACK, null, new TurnAnswer(spec, reported, null));
    }

    /** {@code reported} of a fallback wait: why. */
    private record FallbackReported(Fallback fallback) {
    }

    private record Fallback(String reason, double duration) {
    }

    /**
     * {@code reported}: the feasible {@code choices} the pick was drawn from, and {@code considered}, why
     * the others were not feasible this turn. No draw is reported.
     */
    private static ObjectNode reported(Pick pick, Map<Choice, Choice.Plan> plans) {
        ObjectNode reported = WorldJson.MODEL.toObject(new Reported(pick.names()));
        ObjectNode considered = considered(plans);
        if (considered != null) {
            reported.set("considered", considered);
        }
        return reported;
    }

    /**
     * Each choice that wasn't feasible this turn, by name, with why ({@code infeasible}); null when every
     * choice was.
     */
    private static ObjectNode considered(Map<Choice, Choice.Plan> plans) {
        ObjectNode considered = WorldJson.MODEL.toObject(Map.of());
        plans.forEach((choice, plan) -> {
            if (!plan.feasible()) {
                considered.putObject(choice.name()).put("infeasible", plan.reason());
            }
        });
        return considered.isEmpty() ? null : considered;
    }

    /** {@code reported}: the choices the pick was drawn from. */
    private record Reported(List<String> choices) {
    }
}
