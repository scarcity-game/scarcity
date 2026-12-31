package com.pessimisticit.scarcity.behaviour;

import com.pessimisticit.scarcity.controller.Choice.Plan;
import com.pessimisticit.scarcity.controller.Choice.Situation;
import com.pessimisticit.scarcity.world.model.UnseenAttack;
import com.pessimisticit.scarcity.world.model.rules.Step;

/**
 * With nobody to fight in sight it goes the way an unseen attack came from ({@link UnderFire}, {@link Heading}). With
 * no way that way it stands: whatever walked it elsewhere would have it step back next turn, to and fro.
 *
 * @param onlyNewer only when the attack is later than it last saw a foe: it goes before {@link Search} then
 */
record Tracking(Quarry quarry, Heading heading, UnderFire underFire, Pause pause, boolean onlyNewer)
        implements Behaviour {

    @Override
    public Options options(Situation turn) {
        if (quarry.target(turn).isPresent()) {
            return Options.pass(turn);
        }
        return Options.of(turn, underFire.attack(turn)
                .filter(attack -> !onlyNewer || newerThanSeen(turn, attack))
                .map(attack -> toward(turn, attack)));
    }

    private Plan toward(Situation turn, UnseenAttack attack) {
        return heading.step(turn, Paths.Purpose.ATTACKER, attack.direction().angle())
                .map(to -> Plan.of(Step.INSTANCE.spec(new Step.Params(to)))
                        .withMind(turn.mind().leaving(turn.entity().position())))
                .orElseGet(pause::plan);
    }

    private static boolean newerThanSeen(Situation turn, UnseenAttack attack) {
        return turn.memory().lastSeen().stream().findFirst().map(seen -> attack.time() > seen.time()).orElse(true);
    }
}
