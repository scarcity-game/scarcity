package com.pessimisticit.scarcity.behaviour;

import com.pessimisticit.scarcity.controller.Choice.Plan;
import com.pessimisticit.scarcity.controller.Choice.Situation;
import com.pessimisticit.scarcity.world.model.Mind;
import com.pessimisticit.scarcity.world.model.Mind.Mode;
import com.pessimisticit.scarcity.world.model.UnseenAttack;
import com.pessimisticit.scarcity.world.model.rules.Step;
import java.util.List;
import java.util.Optional;

/**
 * While it flees ({@link Mode#FLEE}) with no foe in sight but under unseen attack ({@link UnderFire}), it runs the
 * other way ({@link Heading}) rather than rest where {@link Flee} thinks itself hidden. Cornered, it stands.
 */
record Retreat(Quarry quarry, Heading heading, UnderFire underFire, Pause pause) implements Behaviour {

    @Override
    public Options options(Situation turn) {
        Mind mind = turn.memory().mind();
        if (mind == null || mind.mode() != Mode.FLEE || quarry.target(turn).isPresent()) {
            return Options.pass(turn);
        }
        Optional<UnseenAttack> attack = underFire.attack(turn);
        if (attack.isEmpty()) {
            return Options.pass(turn);
        }
        return heading.step(turn, Paths.Purpose.FLEE, attack.get().direction().angle() + Math.PI)
                .map(to -> new Options(List.of(Plan.of(Step.INSTANCE.spec(new Step.Params(to)))),
                        mind.toward(null).leaving(turn.entity().position())))
                .orElseGet(() -> new Options(List.of(pause.plan()), mind.toward(null)));
    }
}
