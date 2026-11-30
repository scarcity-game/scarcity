package com.pessimisticit.scarcity.diver;

import com.pessimisticit.scarcity.controller.TurnFrame;
import com.pessimisticit.scarcity.controller.TurnGate;
import com.pessimisticit.scarcity.controller.World;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Where the dive ends (#504): on a level at {@code diver.max-depth} or deeper the diver posts no more intents. It
 * stays up, so its level stands still; the game's owner abandons it (docs/resources.md, "Game status"), or the
 * sweep closes it once it has been idle long enough.
 */
@Component
public class DepthLimit implements TurnGate {

    private static final Logger LOG = LoggerFactory.getLogger(DepthLimit.class);

    private final World world;
    private final int maxDepth;

    public DepthLimit(World world, DiverProperties diverProperties) {
        this.world = world;
        this.maxDepth = diverProperties.maxDepth();
    }

    @Override
    public Optional<String> rest(TurnFrame turn) {
        int depth = world.area(turn.area()).depth();
        if (depth < maxDepth) {
            return Optional.empty();
        }
        LOG.info("{} reached depth {} in {}: the dive ends at {}", turn.entity(), depth, turn.area(), maxDepth);
        return Optional.of("depth " + depth + " is at or past the dive's last, " + maxDepth);
    }
}
