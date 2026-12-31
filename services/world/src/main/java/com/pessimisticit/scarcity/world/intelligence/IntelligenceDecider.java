package com.pessimisticit.scarcity.world.intelligence;

import com.pessimisticit.scarcity.observability.Spans;
import com.pessimisticit.scarcity.world.db.AreaMemories;
import com.pessimisticit.scarcity.world.engine.AreaSnapshot;
import com.pessimisticit.scarcity.world.engine.Decider;
import com.pessimisticit.scarcity.world.engine.Intent;
import com.pessimisticit.scarcity.world.model.Controller;
import com.pessimisticit.scarcity.world.model.Heard;
import com.pessimisticit.scarcity.world.model.Mind;
import com.pessimisticit.scarcity.world.model.Turn;
import com.pessimisticit.scarcity.world.model.TurnAnswer;
import com.pessimisticit.scarcity.world.model.TurnRequest;
import com.pessimisticit.scarcity.world.model.UnseenAttack;
import com.pessimisticit.scarcity.world.model.rules.AreaView;
import java.time.Clock;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Decides intelligence services' turns inside an advance (docs/actions.md, "Game time"): asks the
 * service with the area as the advance has it, so the advance goes on to the next player's or npc's
 * turn. It gives up, and the advance stops with the turn up for the dispatcher to retry, when:
 * <ul>
 * <li>the service fails;</li>
 * <li>it failed within the last {@code timeout}, so a down service doesn't slow every advance;</li>
 * <li>or the advance has run longer than {@code advance-budget}, so no advance holds its area's
 * lock for long.</li>
 * </ul>
 */
public class IntelligenceDecider {

    private static final Logger LOG = LoggerFactory.getLogger(IntelligenceDecider.class);

    private final IntelligenceProperties intelligenceProperties;
    private final IntelligenceClient intelligenceClient;
    private final Spans spans;
    private final Clock clock;
    /** Per principal: when it last failed inside an advance. */
    private final Map<String, Instant> failedAt;

    IntelligenceDecider(IntelligenceProperties intelligenceProperties, IntelligenceClient intelligenceClient,
            Clock clock, Spans spans) {
        this.spans = spans;
        this.intelligenceProperties = intelligenceProperties;
        this.intelligenceClient = intelligenceClient;
        this.clock = clock;
        this.failedAt = new ConcurrentHashMap<>();
    }

    /**
     * What the mob of an intelligence service's {@code intent} remembers once it has looked round, into
     * {@code areaMemories}, with the {@code mind} its service answered (null: as it was): its turn was asked for before
     * this advance, from the same committed area.
     */
    public void observe(AreaSnapshot snapshot, Intent intent, Mind mind, AreaMemories areaMemories) {
        Turn up = snapshot.area().activeEntity();
        if (up != null && up.entity().equals(intent.entity())
                && intent.controller() instanceof Controller.Service caller
                && intelligenceProperties.registered(caller.principal())) {
            new TurnContexts(intelligenceProperties.services().get(caller.principal()), areaMemories)
                    .of(snapshot, up.entity(), up.since()).ifPresent(request -> areaMemories.learn(request, mind));
        }
    }

    /**
     * A decider for one advance starting now, which reads the mobs' memories from {@code areaMemories} and changes them
     * there; {@link Decider#NONE} when no service is registered.
     */
    public Decider forAdvance(AreaMemories areaMemories) {
        if (intelligenceProperties.services().isEmpty()) {
            return Decider.NONE;
        }
        Instant deadline = clock.instant().plus(intelligenceProperties.advanceBudget());
        return new InAdvance(deadline, areaMemories);
    }

    /** The decider of one advance, which may run until {@code deadline}. */
    private final class InAdvance implements Decider {

        private final Instant deadline;
        private final AreaMemories areaMemories;

        InAdvance(Instant deadline, AreaMemories areaMemories) {
            this.deadline = deadline;
            this.areaMemories = areaMemories;
        }

        @Override
        public boolean decides(Controller controller) {
            return controller instanceof Controller.Service service
                    && intelligenceProperties.registered(service.principal());
        }

        @Override
        public Optional<Decision> decide(AreaView areaView, Turn turn) {
            return IntelligenceDecider.this.decide(areaView, turn, deadline, areaMemories);
        }

        @Override
        public void attacked(String id, UnseenAttack unseenAttack) {
            areaMemories.attacked(id, unseenAttack);
        }

        @Override
        public void heard(String id, Heard heard) {
            areaMemories.hear(id, heard);
        }
    }

    /** One turn, in a {@code world.intelligence.turn} span (#592). */
    private Optional<Decider.Decision> decide(AreaView areaView, Turn turn, Instant deadline,
            AreaMemories areaMemories) {
        String principal = ((Controller.Service) turn.controller()).principal();
        return spans.in("world.intelligence.turn", Map.of("scarcity.principal", principal, "scarcity.entity",
                turn.entity()), () -> decide(areaView, turn, principal, deadline, areaMemories));
    }

    private Optional<Decider.Decision> decide(AreaView areaView, Turn turn, String principal, Instant deadline,
            AreaMemories areaMemories) {
        Instant now = clock.instant();
        Instant failed = failedAt.get(principal);
        if (now.isAfter(deadline) || failed != null && now.isBefore(failed.plus(intelligenceProperties.timeout()))) {
            return Optional.empty();
        }
        try {
            IntelligenceProperties.Service service = intelligenceProperties.services().get(principal);
            Optional<TurnRequest> request = spans.in("world.intelligence.context",
                    () -> new TurnContexts(service, areaMemories).of(areaView, turn.entity(), turn.since()));
            if (request.isEmpty()) {
                return Optional.empty();
            }
            TurnAnswer answer = intelligenceClient.turn(principal, request.get());
            failedAt.remove(principal);
            areaMemories.learn(request.get(), answer.mind());
            return Optional.of(new Decider.Decision(answer.actionSpec(), answer.reported()));
        } catch (RuntimeException e) {
            // The advance stops with the turn up; its commit writes the outbox row, retried from there.
            failedAt.put(principal, now);
            LOG.warn("{}'s turn of {} couldn't be decided in the advance, left to the dispatcher: {}", principal,
                    turn.entity(), e.getMessage());
            return Optional.empty();
        }
    }
}
