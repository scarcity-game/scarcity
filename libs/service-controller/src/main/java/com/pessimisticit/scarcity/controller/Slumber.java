package com.pessimisticit.scarcity.controller;

import com.pessimisticit.scarcity.controller.Choice.Plan;
import com.pessimisticit.scarcity.controller.Choice.Situation;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Memory;
import com.pessimisticit.scarcity.world.model.Mind;
import com.pessimisticit.scarcity.world.model.rules.Pursuit;
import com.pessimisticit.scarcity.world.model.rules.Sleep;
import java.util.stream.DoubleStream;
import java.util.stream.Stream;

/**
 * When a mob falls asleep (docs/actions.md, "Dormant mobs"), for every intelligence service: once it has been awake for
 * {@code quiet} game seconds in which it saw no foe and heard nothing, with nobody to follow and no player's or npc's
 * character in sight. Its {@link Mind} has since when it is awake, so every answer has to carry {@link #awake}'s.
 *
 * @param quiet how long, in game seconds, nothing may have stirred it
 * @param sleeping whether mobs sleep at all
 */
public record Slumber(double quiet, boolean sleeping) {

    /** Whether it falls asleep this turn, which comes before all else. */
    public boolean falls(Situation turn) {
        Memory memory = turn.memory();
        if (!able(turn) || memory.mind() == null || memory.mind().awake() == null
                || turn.turnFrame().since() - stirred(memory) < quiet) {
            return false;
        }
        return turn.areaView().entities().values().stream().noneMatch(Entity::occupies)
                && new Pursuit(turn.areaView(), turn.factions(), turn.turnFrame().since())
                        .trail(turn.entity())
                        .isEmpty();
    }

    private boolean able(Situation turn) {
        return sleeping && turn.entity().actions().contains(Sleep.NAME);
    }

    /** When it last woke, saw a foe or heard something. */
    private static double stirred(Memory memory) {
        Mind mind = memory.mind();
        DoubleStream seen = Stream.of(mind.awake(), mind.alarmed())
                .filter(time -> time != null)
                .mapToDouble(time -> time);
        DoubleStream told = DoubleStream.concat(memory.lastSeen().stream().limit(1).mapToDouble(last -> last.time()),
                memory.heard().stream().limit(1).mapToDouble(noise -> noise.time()));
        return DoubleStream.concat(seen, told).max().orElseThrow();
    }

    /** What it has in mind after a {@code turn} it stayed awake, which left it with {@code mind} (null: nothing). */
    public Mind awake(Situation turn, Mind mind) {
        if (!able(turn) || mind != null && mind.awake() != null) {
            return mind;
        }
        double now = turn.turnFrame().since();
        return (mind == null ? new Mind(Mind.Mode.HUNT, now, null, null) : mind).awakeSince(now);
    }

    /** The plan of one that falls asleep with {@code mind}: it counts as awake from the turn it next has. */
    public Plan sleep(Mind mind) {
        return Plan.of(Sleep.specFor()).withMind(mind.awakeSince(null));
    }

    /** {@code sleep}, feasible when it {@link #falls} asleep; then no {@link #unless} choice is. */
    public Choice choice() {
        return new SleepChoice(this);
    }

    /** {@code choice}, but not feasible when it falls asleep; it keeps in mind since when it is awake. */
    public Choice unless(Choice choice) {
        return new AwakeChoice(choice, this);
    }

    private record SleepChoice(Slumber slumber) implements Choice {

        @Override
        public String name() {
            return Sleep.NAME;
        }

        @Override
        public Plan plan(Situation situation) {
            return slumber.falls(situation) ? slumber.sleep(situation.memory().mind()) : Plan.none("not sleepy");
        }
    }

    private record AwakeChoice(Choice choice, Slumber slumber) implements Choice {

        @Override
        public String name() {
            return choice.name();
        }

        @Override
        public Plan plan(Situation situation) {
            if (slumber.falls(situation)) {
                return Plan.none("it falls asleep");
            }
            Plan plan = choice.plan(situation);
            Mind mind = plan.mind() == null ? situation.memory().mind() : plan.mind();
            return plan.feasible() ? plan.withMind(slumber.awake(situation, mind)) : plan;
        }
    }
}
