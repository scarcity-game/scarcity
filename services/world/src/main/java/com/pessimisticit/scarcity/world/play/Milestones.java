package com.pessimisticit.scarcity.world.play;

import com.pessimisticit.scarcity.world.db.GameAggregates;
import com.pessimisticit.scarcity.world.db.GameEvent;
import com.pessimisticit.scarcity.world.db.GameProgress;
import com.pessimisticit.scarcity.world.model.Area;
import com.pessimisticit.scarcity.world.seed.GeneratedAreas.GeneratedArea;
import java.time.Clock;
import org.springframework.stereotype.Component;

/** The notable events of reaching an area no one was in before (docs/games.md, "Totals and notable events"; #586). */
@Component
class Milestones {

    private final GameAggregates gameAggregates;
    private final GameProgress gameProgress;
    private final Clock clock;

    Milestones(GameAggregates gameAggregates, GameProgress gameProgress, Clock clock) {
        this.gameAggregates = gameAggregates;
        this.gameProgress = gameProgress;
        this.clock = clock;
    }

    /** {@code generated} is reached, at the game time {@code time}: called before it is stored in {@code game}. */
    void reached(String game, GeneratedArea generated, double time) {
        Area area = generated.area();
        if (area.depth() > gameProgress.deepest(game)) {
            gameAggregates.record(game, GameEvent.depth(area, time, clock.instant()));
        }
        if (generated.stairsDown().isEmpty()) {
            gameAggregates.record(game, GameEvent.bottom(area, time, clock.instant()));
        }
    }
}
