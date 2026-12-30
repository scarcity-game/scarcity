package com.pessimisticit.scarcity.brawler;

import com.pessimisticit.scarcity.combat.Reach;
import com.pessimisticit.scarcity.combat.StrikeOdds;
import com.pessimisticit.scarcity.combat.ThrowOdds;
import com.pessimisticit.scarcity.world.model.ActionInProgress;
import com.pessimisticit.scarcity.world.model.Capacity;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Uses;
import com.pessimisticit.scarcity.world.model.rules.Actor;
import com.pessimisticit.scarcity.world.model.rules.AreaView;
import com.pessimisticit.scarcity.world.model.rules.Step;

/**
 * How a fight between {@code self} and {@code foe} should go as both are in {@code areaView}, on average and by the
 * odds of the rules themselves ({@link StrikeOdds}, {@link ThrowOdds}). What the foe carries isn't known, only what its
 * looks and numbers tell.
 *
 * @param metres how far {@code self} has to walk before it can strike
 */
record Bout(AreaView areaView, String self, String foe, double metres) {

    /** The share of the foe's hp its next strike should take, for each second until it is struck, the walk included. */
    double strikeWorth() {
        StrikeOdds odds = StrikeOdds.of(areaView, self, foe);
        return share(odds.hit(), odds.damage()) / (walk() + odds.duration());
    }

    /** The share of the foe's hp that throwing {@code item} should take, for each second it takes. */
    double throwWorth(String item) {
        ThrowOdds odds = ThrowOdds.of(areaView, self, foe, item);
        return share(odds.hit(), odds.damage()) / odds.duration();
    }

    /**
     * How many times better this fight is than {@code now}, for {@code seconds} spent on making it so: how much sooner
     * the foe is dead, times how much longer {@code self} lives. Two changes that undo each other are never both above
     * 1.
     */
    double gain(Bout now, double seconds) {
        double sooner = now.secondsToKill() / (seconds + secondsToKill());
        double lasting = now.secondsToLive();
        return Double.isInfinite(lasting) ? sooner : sooner * secondsToLive() / lasting;
    }

    /**
     * Whether the foe leaves {@code self} the next {@code seconds}: it can't strike from where it stands, or is busy
     * for longer. A blow interrupts whatever works only at its end, a hit or a miss.
     */
    boolean leaves(double seconds) {
        Entity other = areaView.peek(foe);
        ActionInProgress busy = other.actionInProgress();
        return !new Reach(other, areaView.peek(self)).inReach(areaView)
                || busy != null && busy.end() > areaView.time() + seconds;
    }

    private double secondsToKill() {
        StrikeOdds odds = StrikeOdds.of(areaView, self, foe);
        return walk() + odds.duration() / share(odds.hit(), odds.damage());
    }

    /** Infinity against a foe that can't strike. */
    private double secondsToLive() {
        if (areaView.peek(foe).attributes() == null) {
            return Double.POSITIVE_INFINITY;
        }
        double time = areaView.time();
        StrikeOdds odds = StrikeOdds.of(areaView, foe, self);
        Entity own = areaView.peek(self);
        double mended = Math.min(own.maxHp(), own.changed(Capacity.MENDING, 0.0, time) * secondsToKill());
        double hp = hp(self) + mended + own.left(Uses.Use.ABSORB, time)
                + own.left(Uses.Use.DODGE, time) * odds.damage().mean();
        return hp * odds.duration() / (odds.hit().chance() * odds.damage().mean());
    }

    private double share(StrikeOdds.Hit hit, StrikeOdds.Wound damage) {
        double hp = hp(foe);
        return hit.chance() * Math.min(damage.mean(), hp) / hp;
    }

    private double hp(String id) {
        return areaView.peek(id).asOf(areaView.time()).hp();
    }

    /** The seconds its walk takes. */
    private double walk() {
        return metres == 0.0 ? 0.0
                : metres / Step.INSTANCE.distanceIn(1.0, new Actor(self, areaView.peek(self), areaView));
    }
}
