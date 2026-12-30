package com.pessimisticit.scarcity.predator;

import com.pessimisticit.scarcity.combat.Reach;
import com.pessimisticit.scarcity.combat.Strike;
import com.pessimisticit.scarcity.controller.Choice.Plan;
import com.pessimisticit.scarcity.controller.Choice.Situation;
import com.pessimisticit.scarcity.controller.Slumber;
import com.pessimisticit.scarcity.hunting.Alarm;
import com.pessimisticit.scarcity.hunting.Flight;
import com.pessimisticit.scarcity.hunting.Paths;
import com.pessimisticit.scarcity.hunting.Quarry;
import com.pessimisticit.scarcity.hunting.Roaming;
import com.pessimisticit.scarcity.hunting.Trail;
import com.pessimisticit.scarcity.world.model.Draws;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Mind;
import com.pessimisticit.scarcity.world.model.Mind.Mode;
import com.pessimisticit.scarcity.world.model.mob.Species;
import com.pessimisticit.scarcity.world.model.rules.Step;
import com.pessimisticit.scarcity.world.model.rules.Wait;
import com.pessimisticit.scarcity.world.model.rules.Yell;
import java.util.Optional;
import java.util.random.RandomGenerator;

/**
 * What a beast does with its turn, and the {@link Mind} it has afterwards. Hunting, it yells as it first notices a foe
 * ({@link Alarm}), strikes the nearest foe in reach, goes to it round walls, follows one by the stairs, looks where it
 * last saw one, goes toward a noise, or roams; one that hunts in a pack holds back near its quarry for the others.
 * Once its hp falls below its nerve it flees: out of its foes' sight, where it rests until it has healed. Cornered, it
 * fights. With nothing to do for long, it sleeps ({@link Slumber}).
 */
final class Hunter {

    /** How much beasts of one species differ in nerve: the draw's sd, as a share of the species' value. */
    private static final double NERVE_SPREAD = 0.2;

    private final PredatorProperties settings;
    private final Quarry quarry;
    private final Alarm alarm;
    private final Slumber slumber;
    private final Trail trail;
    private final Roaming roaming;
    private final Flight flight;
    private final RandomGenerator rng;
    /** The turn this thread is planning, and its plan: the choices ask one after the other. */
    private final ThreadLocal<Planned> planned;

    /**
     * @param yelling whether beasts yell at all
     * @param sleeping whether they sleep at all
     */
    Hunter(PredatorProperties settings, Paths paths, RandomGenerator rng, boolean yelling, boolean sleeping) {
        double maxDistance = settings.stepSettings().maxDistance();
        this.settings = settings;
        this.quarry = new Quarry(paths);
        this.alarm = new Alarm(quarry, settings.alarmSettings().quiet(), yelling);
        this.slumber = new Slumber(settings.sleepSettings().quiet(), sleeping);
        this.trail = new Trail(quarry, paths, maxDistance);
        this.roaming = new Roaming(maxDistance, settings.searchSettings().maxAge(),
                settings.searchSettings().maxHeardAge(), rng, paths);
        this.flight = new Flight(maxDistance, paths);
        this.rng = rng;
        this.planned = new ThreadLocal<>();
    }

    private record Planned(Situation turn, Plan plan) {
    }

    /** An action and what the beast has in mind with it. */
    private record Act(Plan plan, Mind mind) {
    }

    /** The one plan for {@code turn}, made once. */
    Plan plan(Situation turn) {
        Planned last = planned.get();
        if (last == null || last.turn() != turn) {
            Act act = act(turn);
            last = new Planned(turn, act.plan().withMind(act.mind()));
            planned.set(last);
        }
        return last.plan();
    }

    private Act act(Situation turn) {
        double now = turn.turnFrame().since();
        Mind mind = turn.memory().mind();
        if (mind == null || mind.nerve() == null) {
            mind = (mind == null ? new Mind(Mode.HUNT, now, null, null) : mind.in(Mode.HUNT, now))
                    .withNerve(nerve(turn.entity()));
        }
        double share = share(turn.entity().asOf(now));
        boolean fleeing = mind.mode() == Mode.FLEE ? share < settings.fleeSettings().until() : share < mind.nerve();
        if (!fleeing && slumber.falls(turn)) {
            Plan sleep = slumber.sleep(mind.in(Mode.HUNT, now));
            return new Act(sleep, sleep.mind());
        }
        Act act = fleeing ? flee(turn, mind) : hunt(turn, mind, share);
        return new Act(act.plan(), slumber.awake(turn, alarm.after(turn, act.mind())));
    }

    /** The share of its max hp below which this one flees, varied around its species'. */
    private double nerve(Entity self) {
        double usual = self instanceof Species species ? species.fleesBelow() : 0.0;
        return usual > 0.0 ? new Draws(rng).vary(usual, NERVE_SPREAD).value() : 0.0;
    }

    private double share(Entity self) {
        return self.hp() == null || self.maxHp() == null ? 1.0 : self.hp() / self.maxHp();
    }

    private Act flee(Situation turn, Mind before) {
        Mind mind = before.in(Mode.FLEE, turn.turnFrame().since()).toward(before.goal());
        if (flight.hidden(turn)) {
            return new Act(rest(), mind.toward(null));
        }
        return flight.run(turn, mind.goal())
                .map(run -> new Act(Plan.of(Step.INSTANCE.spec(new Step.Params(run.to()))), mind.toward(run.goal())))
                .orElseGet(() -> new Act(strike(turn).orElseGet(this::rest), mind.toward(null)));
    }

    private Act hunt(Situation turn, Mind before, double share) {
        double now = turn.turnFrame().since();
        Optional<Entity> target = quarry.target(turn);
        if (target.isEmpty()) {
            Plan plan = seek(turn);
            return new Act(plan, before.in(Mode.HUNT, now).leaving(plan.mind() == null ? null : plan.mind().left()));
        }
        if (alarm.yells(turn)) {
            return new Act(Plan.of(Yell.specFor()), before.in(Mode.HUNT, now));
        }
        Optional<Plan> strike = strike(turn);
        if (strike.isPresent()) {
            return new Act(strike.get(), before.in(Mode.POUNCE, now));
        }
        Mind mind = before.in(share < 1.0 ? Mode.POUNCE : approach(turn, before, target.get()), now);
        return new Act(mind.mode() == Mode.GATHER ? rest() : chase(turn), mind);
    }

    /**
     * With no foe in sight: after one that left by the stairs, else to where it last saw one, toward a noise, or
     * anywhere.
     */
    private Plan seek(Situation turn) {
        Plan follow = trail.plan(turn);
        Plan plan = follow.feasible() ? follow : roaming.plan(turn);
        return plan.feasible() ? plan : rest();
    }

    /** Whether it goes on, holds back for its pack, or goes in, unhurt and with {@code target} out of reach. */
    private Mode approach(Situation turn, Mind before, Entity target) {
        double distance = settings.packSettings().distance();
        boolean patient = before.mode() != Mode.GATHER
                || turn.turnFrame().since() - before.since() < settings.packSettings().patience();
        if (before.mode() == Mode.POUNCE || !patient) {
            return Mode.POUNCE;
        }
        if (turn.entity().position().distanceTo(target.position()) > distance) {
            return Mode.HUNT;
        }
        return new Pack(turn).straggles(target, distance) ? Mode.GATHER : Mode.POUNCE;
    }

    private Optional<Plan> strike(Situation turn) {
        return quarry.target(turn).filter(target -> new Reach(turn.entity(), target).inReach(turn.areaView()))
                .map(target -> Plan.of(Strike.specFor(target.id())));
    }

    private Plan chase(Situation turn) {
        return quarry.step(turn, settings.stepSettings().maxDistance())
                .map(to -> Plan.of(Step.INSTANCE.spec(new Step.Params(to))))
                .orElseGet(this::rest);
    }

    private Plan rest() {
        return Plan.of(Wait.INSTANCE.spec(new Wait.Params(settings.waitSettings().duration())));
    }
}
