package com.pessimisticit.scarcity.combat;

import com.pessimisticit.scarcity.world.model.Creature;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.InvalidAction;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.WeaponStats;
import com.pessimisticit.scarcity.world.model.rules.Actor;
import com.pessimisticit.scarcity.world.model.rules.AreaView;
import com.pessimisticit.scarcity.world.model.rules.Proc;
import java.util.List;

/**
 * What a {@code strike} would draw, worked out by the rules that would draw it ({@link MeleeAttack},
 * {@link Damage}, {@link Strike}), so a player can weigh a blow before striking it (docs/actions.md, "Odds").
 * Nothing is drawn and nothing changes.
 *
 * @param hit the odds of hitting
 * @param damage the hp a hit takes
 * @param duration the seconds the strike takes
 */
public record StrikeOdds(Hit hit, Wound damage, double duration) {

    /**
     * The {@code hit} draw, a gaussian that hits above 0. Its mean is {@code ln(accuracy / evasion)}.
     *
     * @param chance the probability that it does
     * @param crushing when it does and is crushing
     * @param accuracy the striker's, whose sheet says what it is made of
     * @param evasion the target's, likewise
     */
    public record Hit(double mean, double sd, double chance, Crushing crushing, double accuracy, double evasion) {

        /** The draw of a crushing hit is {@code above} this ({@link MeleeAttack#crushingAbove}): its {@code chance}. */
        public record Crushing(double above, double chance) {

            /** That of a {@code hit} draw of {@code mean}. */
            static Crushing of(double mean) {
                double above = MeleeAttack.crushingAbove(mean);
                return new Crushing(above, chanceAbove(above, mean));
            }
        }

        static Hit of(MeleeAttack.Blow blow) {
            double mean = blow.hitMean();
            return new Hit(mean, MeleeAttack.HIT_SD, chanceAbove(0.0, mean), Crushing.of(mean),
                    blow.accuracy().value(), blow.evasion().value());
        }
    }

    /**
     * The hp a hit takes, after the target's armour.
     *
     * @param mean the average of all hits, the crushing ones and what procs do to them too
     * @param plain the {@code damage} draw of a hit that isn't crushing and sets off no proc
     * @param crushing that of one that is crushing
     * @param procs those the weapon has for this striker: each multiplies either draw, by itself
     */
    public record Wound(double mean, Drawn plain, Drawn crushing, List<Proc.Odds> procs) {

        /** A split gaussian ({@link DamageRoll}) truncated at 0, and its mean. */
        public record Drawn(double mode, double left, double right, double mean) {

            private Drawn times(double factor) {
                return new Drawn(mode * factor, left * factor, right * factor, mean * factor);
            }
        }

        /** What {@code striker}'s hit by {@code blow} with {@code weapon} takes from {@code struck} at {@code time}. */
        static Wound of(MeleeAttack.Blow blow, Entity striker, WeaponStats weapon, Entity struck, double time) {
            Protection armour = struck instanceof Creature creature ? creature.protection(time)
                    : Protection.NONE;
            DamageRoll roll = DamageRoll.of(blow.force(), 1.0);
            double share = Damage.taken(1.0, weapon.damageTypes(), armour);
            Drawn plain = new Drawn(roll.mode(), roll.left(), roll.right(), roll.mean()).times(share);
            Drawn crushing = plain.times(MeleeAttack.CRUSHING_DAMAGE);
            Hit hit = Hit.of(blow);
            double crushes = hit.crushing().chance() / hit.chance();
            double mean = plain.mean() * (1 - crushes) + crushing.mean() * crushes;
            List<Proc.Odds> procs = Procs.STANDARD.odds(striker, weapon);
            return new Wound(mean * Procs.averageDamage(procs), plain, crushing, procs);
        }
    }

    /**
     * The odds of {@code striker} striking {@code target} as both are now, whether or not it is within reach.
     *
     * @throws InvalidAction if the striker can't strike, or the target isn't there to be hurt
     */
    public static StrikeOdds of(AreaView areaView, String striker, String target) {
        Entity source = areaView.peek(striker);
        if (source.attributes() == null) {
            throw new InvalidAction("striker: " + striker + " has no attributes to strike with");
        }
        Entity struck = target(target, areaView);
        Arms arms = new Arms(source.affected(areaView.time()));
        WeaponStats weapon = arms.weapon();
        MeleeAttack.Blow blow = MeleeAttack.Blow.of(areaView, striker, target, weapon);
        return new StrikeOdds(Hit.of(blow), Wound.of(blow, source, weapon, struck, areaView.time()),
                arms.seconds() / new Actor(striker, source, areaView).quickness());
    }

    /**
     * The entity {@code target}, which there are odds of hurting.
     *
     * @throws InvalidAction if it isn't there to be hurt
     */
    static Entity target(String target, AreaView areaView) {
        if (!areaView.exists(target)) {
            throw new InvalidAction("target: no entity " + target + " in the area");
        }
        Entity struck = areaView.peek(target);
        if (!struck.damageable()) {
            throw new InvalidAction("target: " + target + " has no hp");
        }
        return struck;
    }

    /** The probability that a {@code hit} draw of {@code mean} is above {@code least}. */
    private static double chanceAbove(double least, double mean) {
        return normalCdf((mean - least) / MeleeAttack.HIT_SD);
    }

    /** The standard normal distribution function, to within 7.5e-8 (Abramowitz and Stegun, 26.2.17). */
    private static double normalCdf(double z) {
        double x = 1 / (1 + 0.2316419 * Math.abs(z));
        double series = x * (0.319381530 + x * (-0.356563782 + x * (1.781477937
                + x * (-1.821255978 + x * 1.330274429))));
        double tail = Math.exp(-z * z / 2) / Math.sqrt(2 * Math.PI) * series;
        return z >= 0 ? 1 - tail : tail;
    }
}
