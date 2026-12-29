package com.pessimisticit.scarcity.world.play;

import com.pessimisticit.scarcity.observability.Spans;
import com.pessimisticit.scarcity.world.db.AreaMemories;
import com.pessimisticit.scarcity.world.engine.AdvanceResult;
import com.pessimisticit.scarcity.world.engine.AreaSnapshot;
import com.pessimisticit.scarcity.world.engine.Engine;
import com.pessimisticit.scarcity.world.engine.Intent;
import com.pessimisticit.scarcity.world.intelligence.IntelligenceDecider;
import com.pessimisticit.scarcity.world.model.Mind;
import com.pessimisticit.scarcity.world.model.rules.Catalogue;
import java.util.Optional;
import java.util.random.RandomGenerator;
import org.springframework.stereotype.Component;

/**
 * The engine as world runs it: the rules' catalogue, the service's one random source, and the
 * intelligence services deciding their turns inside each advance ({@link IntelligenceDecider}).
 */
@Component
class Engines {

    private final Catalogue catalogue;
    private final RandomGenerator rng;
    private final IntelligenceDecider intelligenceDecider;
    private final Spans spans;

    Engines(Catalogue catalogue, RandomGenerator rng, IntelligenceDecider intelligenceDecider, Spans spans) {
        this.catalogue = catalogue;
        this.rng = rng;
        this.intelligenceDecider = intelligenceDecider;
        this.spans = spans;
    }

    /**
     * {@link Engine#advance}, through every intelligence service's turn to the next player's or npc's; what their mobs
     * remember is read from {@code areaMemories} and changed there. {@code mind} is what an intelligence service
     * answered with the intent; null for none. A {@code world.engine} span (#592).
     */
    AdvanceResult advance(AreaSnapshot snapshot, Intent intent, long nextSeq, Mind mind, AreaMemories areaMemories) {
        return spans.in("world.engine", () -> {
            intelligenceDecider.observe(snapshot, intent, mind, areaMemories);
            AdvanceResult result = engine(areaMemories).advance(snapshot, intent, rng, nextSeq);
            result.blocked().keySet().forEach(areaMemories::takeBack);
            return result;
        });
    }

    /** {@link Engine#warmUp}, its mobs' turns decided inside it, in a {@code world.engine.warm-up} span. */
    Optional<AdvanceResult> warmUp(AreaSnapshot snapshot, double until, long nextSeq, AreaMemories areaMemories) {
        return spans.in("world.engine.warm-up", () -> {
            Optional<AdvanceResult> result = engine(areaMemories).warmUp(snapshot, until, rng, nextSeq);
            result.ifPresent(warmed -> warmed.blocked().keySet().forEach(areaMemories::takeBack));
            return result;
        });
    }

    /** {@link Engine#requireTurn}. */
    void requireTurn(AreaSnapshot snapshot, String entity, Long ifVersion) {
        new Engine(catalogue).requireTurn(snapshot, entity, ifVersion);
    }

    /** {@link Engine#refresh}. */
    Optional<AdvanceResult> refresh(AreaSnapshot snapshot, long nextSeq) {
        return new Engine(catalogue).refresh(snapshot, nextSeq);
    }

    /** The engine of one advance, which may go on deciding turns from now. */
    private Engine engine(AreaMemories areaMemories) {
        return new Engine(catalogue, intelligenceDecider.forAdvance(areaMemories));
    }
}
