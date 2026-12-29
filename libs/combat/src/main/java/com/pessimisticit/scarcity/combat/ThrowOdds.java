package com.pessimisticit.scarcity.combat;

import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.InvalidAction;
import com.pessimisticit.scarcity.world.model.WeaponStats;
import com.pessimisticit.scarcity.world.model.rules.Actor;
import com.pessimisticit.scarcity.world.model.rules.AreaView;

/**
 * What a {@code throw} would draw, worked out by the rules that would draw it, as {@link StrikeOdds} are a strike's
 * (docs/actions.md, "Odds"). Nothing is drawn and nothing changes.
 *
 * @param hit the odds of hitting
 * @param damage the hp a hit takes
 * @param duration the seconds the throw takes
 * @param range the metres the thrower throws the item, edge to edge
 * @param distance the metres to the target, edge to edge; beyond {@code range} the throw is refused
 */
public record ThrowOdds(StrikeOdds.Hit hit, StrikeOdds.Wound damage, double duration, double range, double distance) {

    /**
     * The odds of {@code thrower} throwing {@code item} at {@code target} as all are now, in range or not.
     *
     * @throws InvalidAction if the thrower carries no such throwable item, or the target isn't there to be hurt
     */
    public static ThrowOdds of(AreaView areaView, String thrower, String target, String item) {
        Entity source = areaView.peek(thrower);
        if (source.radius() == null) {
            throw new InvalidAction("thrower: " + thrower + " has no radius to throw from");
        }
        Missile missile = Missile.of(areaView, thrower, item);
        Entity struck = StrikeOdds.target(target, areaView);
        if (struck.radius() == null) {
            throw new InvalidAction("target: " + target + " has no radius; only a circle can be thrown at");
        }
        WeaponStats weapon = missile.weapon();
        MeleeAttack.Blow blow = MeleeAttack.Blow.of(areaView, thrower, target, weapon);
        return new ThrowOdds(StrikeOdds.Hit.around(blow.hitMean()),
                StrikeOdds.Wound.of(blow, weapon, struck, areaView.time()),
                Throw.seconds(source.affected(areaView.time()).skill(LineAttack.THROWING))
                        / new Actor(thrower, source, areaView).quickness(),
                missile.range(), new Reach(source, struck).gap());
    }
}
