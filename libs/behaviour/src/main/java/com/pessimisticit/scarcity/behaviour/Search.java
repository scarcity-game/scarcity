package com.pessimisticit.scarcity.behaviour;

import com.pessimisticit.scarcity.controller.Choice.Situation;

/**
 * With nobody to fight in sight it goes to where it last saw a foe (#1552): the one seen latest, if that was at most
 * {@code maxAge} game seconds ago and there is a way. world forgets the place once it has been there, so it looks there
 * once.
 */
record Search(Quarry quarry, Paths paths, double maxAge) implements Behaviour {

    @Override
    public Options options(Situation turn) {
        if (quarry.target(turn).isPresent()) {
            return Options.pass(turn);
        }
        return Options.of(turn, turn.memory().lastSeen().stream().findFirst()
                .filter(seen -> turn.turnFrame().since() - seen.time() <= maxAge)
                .flatMap(seen -> paths.goAfresh(Paths.Purpose.SEARCH, turn, seen.position())));
    }
}
