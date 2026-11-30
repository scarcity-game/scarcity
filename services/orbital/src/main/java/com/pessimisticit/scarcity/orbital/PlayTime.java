package com.pessimisticit.scarcity.orbital;

import com.pessimisticit.scarcity.controller.TurnFrame;
import com.pessimisticit.scarcity.controller.TurnGate;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Where the orbiter's play ends (#576): a turn that comes at {@code orbital.max-time} game seconds or later gets no
 * intent. The orbiter stays up, so its area stands still; the game's owner abandons it (docs/resources.md, "Game
 * status"), or the sweep closes it once it has been idle long enough.
 */
@Component
public class PlayTime implements TurnGate {

    private static final Logger LOG = LoggerFactory.getLogger(PlayTime.class);

    private final double maxTime;

    public PlayTime(OrbitalProperties orbitalProperties) {
        this.maxTime = orbitalProperties.maxTime();
    }

    @Override
    public Optional<String> rest(TurnFrame turn) {
        if (turn.since() < maxTime) {
            return Optional.empty();
        }
        LOG.info("{}'s turn in {} came at game time {}: its play ends at {}", turn.entity(), turn.area(),
                turn.since(), maxTime);
        return Optional.of("game time " + turn.since() + " is at or past the orbiter's last, " + maxTime);
    }
}
