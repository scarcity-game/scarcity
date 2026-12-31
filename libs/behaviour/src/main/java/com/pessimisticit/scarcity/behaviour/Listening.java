package com.pessimisticit.scarcity.behaviour;

import com.pessimisticit.scarcity.controller.Choice.Plan;
import com.pessimisticit.scarcity.controller.Choice.Situation;
import com.pessimisticit.scarcity.world.model.Heard;
import com.pessimisticit.scarcity.world.model.rules.Step;
import java.util.Comparator;

/**
 * With nobody to fight in sight it goes toward the loudest noise it heard at most {@code maxAge} game seconds ago
 * (#1586). It knows only the direction, so it goes by {@link Heading}, and draws nothing.
 */
record Listening(Quarry quarry, Heading heading, double maxAge) implements Behaviour {

    @Override
    public Options options(Situation turn) {
        if (quarry.target(turn).isPresent()) {
            return Options.pass(turn);
        }
        return Options.of(turn, turn.memory().heard().stream()
                .filter(noise -> noise.direction() != null && turn.turnFrame().since() - noise.time() <= maxAge)
                .max(Comparator.comparingDouble(Heard::loudness))
                .flatMap(noise -> heading.step(turn, Paths.Purpose.NOISE, noise.direction().angle()))
                .map(to -> Plan.of(Step.INSTANCE.spec(new Step.Params(to)))
                        .withMind(turn.mind().leaving(turn.entity().position()))));
    }
}
