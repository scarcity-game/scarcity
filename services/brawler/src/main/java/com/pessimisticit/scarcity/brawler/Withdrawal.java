package com.pessimisticit.scarcity.brawler;

import com.pessimisticit.scarcity.controller.Choice;
import com.pessimisticit.scarcity.controller.Choice.Plan;
import com.pessimisticit.scarcity.controller.Choice.Situation;
import com.pessimisticit.scarcity.hunting.Flight;
import com.pessimisticit.scarcity.hunting.Trail;
import com.pessimisticit.scarcity.world.model.Mind;
import com.pessimisticit.scarcity.world.model.Mind.Mode;
import com.pessimisticit.scarcity.world.model.rules.Step;
import com.pessimisticit.scarcity.world.model.rules.Wait;

/**
 * Getting out of sight of a foe it can't get at (#1502), planned once per turn and shared by the choices
 * ({@link #before}). One with no way to its foe and nothing else to do about it stays until it is hurt: who is in the
 * way often moves on. Then it goes to the nearest place its foes don't see and waits there, for {@code patience} or
 * until it is as well as before, and goes to look. Its {@link Mind} has how well it was ({@link Mind#stuck}), so if it
 * finds the way still blocked it leaves again without another blow.
 */
final class Withdrawal {

    private final Fight fight;
    private final Trail trail;
    private final Flight flight;
    private final BrawlerProperties settings;
    private Situation situation;
    private Plan lastPlan;

    Withdrawal(Fight fight, Trail trail, Flight flight, BrawlerProperties settings) {
        this.fight = fight;
        this.trail = trail;
        this.flight = flight;
        this.settings = settings;
    }

    /** {@code choice}, but on a turn it withdraws only that, if it is the action it does so by. */
    Choice before(Choice choice) {
        return new Before(this, choice);
    }

    /** This turn's {@code step} or {@code wait} of a withdrawal; not feasible when there is no cause for one. */
    synchronized Plan plan(Situation turn) {
        if (turn != situation) {
            lastPlan = withdraws(turn) ? withdraw(turn) : Plan.none("it needn't withdraw");
            situation = turn;
        }
        return lastPlan;
    }

    private boolean withdraws(Situation turn) {
        Mind mind = turn.memory().mind();
        if (mind == null || mind.stuck() == null || hp(turn) >= mind.stuck()) {
            return false;
        }
        if (fight.on(turn)) {
            return fight.cutOff(turn) && fight.plans(turn).isEmpty();
        }
        return mind.mode() == Mode.FLEE && turn.turnFrame().since() - mind.since() < settings.withdrawSettings()
                .patience() && !turn.memory().lastSeen().isEmpty() && !trail.plan(turn).feasible();
    }

    private Plan withdraw(Situation turn) {
        Mind before = turn.memory().mind();
        Mind mind = before.in(Mode.FLEE, turn.turnFrame().since());
        if (!fight.on(turn) && flight.hidden(turn)) {
            return waiting().withMind(mind);
        }
        return flight.hide(turn, before.goal())
                .map(run -> Plan.of(Step.INSTANCE.spec(new Step.Params(run.to()))).withMind(mind.toward(run.goal())))
                .orElseGet(() -> waiting().withMind(mind));
    }

    private Plan waiting() {
        return Plan.of(Wait.INSTANCE.spec(new Wait.Params(settings.waitSettings().duration())));
    }

    /** What it has in mind after a turn it did not withdraw, which left it with {@code mind} (null: nothing). */
    private Mind after(Situation turn, Mind mind) {
        double now = turn.turnFrame().since();
        Double stuck = stuck(turn, mind == null ? null : mind.stuck());
        if (mind == null) {
            return stuck == null ? null : new Mind(Mode.HUNT, now, null, null).stuckAt(stuck);
        }
        Mind hunting = mind.mode() == Mode.FLEE ? mind.in(Mode.HUNT, now).leaving(mind.left()) : mind;
        return hunting.stuckAt(stuck);
    }

    /**
     * The most hp it has had since it lost the way to its foe, having had {@code before} (null: it wasn't cut off);
     * null once it has a way again or has given its foes up.
     */
    private Double stuck(Situation turn, Double before) {
        if (!fight.on(turn)) {
            return turn.memory().lastSeen().isEmpty() ? null : before;
        }
        if (!fight.cutOff(turn)) {
            return null;
        }
        return before == null ? Double.valueOf(hp(turn)) : Double.valueOf(Math.max(before, hp(turn)));
    }

    private static double hp(Situation turn) {
        return turn.entity().asOf(turn.turnFrame().since()).hp();
    }

    private record Before(Withdrawal withdrawal, Choice choice) implements Choice {

        @Override
        public String name() {
            return choice.name();
        }

        @Override
        public Plan plan(Situation turn) {
            Plan withdrawing = withdrawal.plan(turn);
            if (withdrawing.feasible()) {
                return withdrawing.actionSpec().type().equals(name()) ? withdrawing : Plan.none("it withdraws");
            }
            Plan plan = choice.plan(turn);
            Mind mind = plan.mind() == null ? turn.memory().mind() : plan.mind();
            return plan.feasible() ? plan.withMind(withdrawal.after(turn, mind)) : plan;
        }
    }
}
