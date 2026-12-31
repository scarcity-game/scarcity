package com.pessimisticit.scarcity.combat;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.pessimisticit.scarcity.world.model.Check;
import com.pessimisticit.scarcity.world.model.Creature;
import com.pessimisticit.scarcity.world.model.DamageType;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Draw;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.Progression;
import com.pessimisticit.scarcity.world.model.Protection;
import com.pessimisticit.scarcity.world.model.Soft;
import com.pessimisticit.scarcity.world.model.Uses;
import com.pessimisticit.scarcity.world.model.rules.AreaView;
import com.pessimisticit.scarcity.world.model.rules.Bleed;
import com.pessimisticit.scarcity.world.model.rules.Die;
import com.pessimisticit.scarcity.world.model.rules.DiscoverSkill;
import com.pessimisticit.scarcity.world.model.rules.Effect;
import com.pessimisticit.scarcity.world.model.rules.EffectContext;
import com.pessimisticit.scarcity.world.model.rules.LogTag;
import com.pessimisticit.scarcity.world.model.rules.MessageType;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * {@code damage}: lowers the target's {@code hp} by a split gaussian draw ({@link Draw.SplitGaussian})
 * truncated to [{@code min}, {@code max}), mitigated by its armour, not below 0. The draw is split by
 * {@code damageTypes}, and each typed part is divided by {@code 1 + soft(armour of that type, ARMOUR_K)}, the
 * target's {@link Creature#protection} (natural armour and what it wears; none for a target that is no creature):
 * no new draw, no cap, and damage never reaches 0 unless the draw was 0. A target left at 0
 * is dead: the effect triggers {@code die} of it, in the same advance, which leaves its corpse.
 * {@code from} is where the blow came from (the striker, the line attack's start): a creature with a
 * {@code bloodColor} that lost hp first triggers {@code bleed}, with the fraction of its hp it lost. A creature that
 * lost hp and lives discovers {@link Progression#TOUGHNESS} ({@code discover-skill}) if it has not.
 * What gets through the armour a shell takes first ({@link Uses.Use#ABSORB}), as far as it goes.
 * Its hp is first brought up to date with what it regained ({@link Entity#asOf}), and it regains hp
 * from then on ({@link Creature#struck}).
 * {@code damageTypes} is how the blow splits by type. A target that is gone or has no {@code hp} is skipped, with
 * no draw.
 *
 * <p>Then the target's charges may answer ({@link Answers}): one that negates the damage leaves it as it was, and after
 * a melee blow, one with a {@code striker}, that cost it hp and left it alive, what they set off runs as its own.
 */
public final class Damage implements Effect<Damage.Params> {

    /** The {@code k} of armour's {@link Soft} curve: 10 armour removes about 56% of a blow's damage, 100 about 77%. */
    public static final double ARMOUR_K = 4.0;

    public static final Damage INSTANCE =
            new Damage(Bleed.INSTANCE, Die.INSTANCE, DiscoverSkill.INSTANCE, Answers.STANDARD);

    private final Effect<Bleed.Params> bleed;
    private final Effect<Die.Params> die;
    private final Effect<DiscoverSkill.Params> discoverSkill;

    private final Answers answers;

    Damage(Effect<Bleed.Params> bleed, Effect<Die.Params> die, Effect<DiscoverSkill.Params> discoverSkill,
            Answers answers) {
        this.bleed = bleed;
        this.die = die;
        this.discoverSkill = discoverSkill;
        this.answers = answers;
    }

    /** {@code striker} is whose melee blow it is; absent for a throw. */

    public record Params(
            @JsonProperty(required = true) String target,
            @JsonProperty(required = true) Position from,
            @JsonProperty(required = true) double mode,
            @JsonProperty(required = true) double left,
            @JsonProperty(required = true) double right,
            @JsonProperty(required = true) double min,
            @JsonProperty(required = true) double max,
            @JsonProperty(required = true) DamageTypes damageTypes,
            String striker) {
        public Params {
            Check.of("target").text(target);
            Check.of("from").required(from);
            new DamageRoll(mode, left, right, min, max);
            Check.of("damageTypes").required(damageTypes);
        }

        public static Params of(String target, Position from, DamageRoll roll, DamageTypes damageTypes) {
            return of(target, from, roll, damageTypes, null);
        }

        public static Params of(String target, Position from, DamageRoll roll, DamageTypes damageTypes,
                String striker) {
            return new Params(target, from, roll.mode(), roll.left(), roll.right(), roll.min(), roll.max(),
                    damageTypes, striker);
        }
    }

    /**
     * What one damage type of the blow came to: the {@code damage} drawn of it, the target's {@code armour} against
     * it, the {@code divisor} ({@code 1 + soft(armour, ARMOUR_K)}) and the damage {@code taken}
     * ({@code damage / divisor}).
     */
    public record Part(double damage, double armour, double divisor, double taken) {
    }

    /**
     * The result when the target's hp changed: {@code taken} is the hp lost in all, the sum of the {@code types}'
     * parts (by {@link DamageType#wireName()}), and it is lost unless that leaves less than 0.
     *
     * @param absorbed how much of {@code taken} a shell took instead of its hp ({@link Uses.Use#ABSORB}); absent for
     *                 none
     * @param answers the names of the charges that answered it ({@link Answer}); absent for none. One that negated it
     *                left {@code hpAfter} at {@code hpBefore}, whatever was {@code taken}
     */
    public record Result(double hpBefore, double hpAfter, double taken, Map<String, Part> types, Double absorbed,
            List<String> answers) {
    }

    /** The result when there was nothing to damage. */
    public record Skipped(String skipped) {
    }

    @Override
    public String name() {
        return "damage";
    }

    @Override
    public Class<Params> params() {
        return Params.class;
    }

    @Override
    public LogTag logTag(Params params, AreaView areaView, String source) {
        return MessageType.DAMAGE.involving(areaView, params.target(), source);
    }

    /** The hp that {@code damage} split by {@code damageTypes} takes through {@code armour}; proportional to it. */
    static double taken(double damage, DamageTypes damageTypes, Protection armour) {
        return total(mitigated(damage, damageTypes, armour));
    }

    private static double total(Map<String, Part> types) {
        return types.values().stream().mapToDouble(Part::taken).sum();
    }

    /** What {@code armour} against a type divides the damage of that type by: {@code 1 + soft(armour, ARMOUR_K)}. */
    static double divisor(double armour) {
        return 1.0 + new Soft(ARMOUR_K).of(armour);
    }

    /** The drawn {@code damage} split by {@code damageTypes} and divided by {@code armour} of each type. */
    private static Map<String, Part> mitigated(double damage, DamageTypes damageTypes, Protection armour) {
        Map<String, Part> types = new LinkedHashMap<>();
        for (DamageType type : DamageType.values()) {
            double part = damage * damageTypes.of(type);
            double typeArmour = armour.of(type);
            double divisor = divisor(typeArmour);
            types.put(type.wireName(), new Part(part, typeArmour, divisor, part / divisor));
        }
        return types;
    }

    @Override
    public void run(Params params, EffectContext ctx) {
        Entity target = ctx.exists(params.target()) ? ctx.peek(params.target()).asOf(ctx.time()) : null;
        if (target == null || !target.damageable()) {
            ctx.result(new Skipped("no hp"));
            return;
        }
        Draw.SplitGaussian draw = ctx.draw("damage", ctx.draws().splitGaussian(params.mode(), params.left(),
                params.right(), new Draw.Truncate(params.min(), params.max())));
        Protection armour = target instanceof Creature creature ? creature.protection(ctx.time()) : Protection.NONE;
        Map<String, Part> types = mitigated(draw.value(), params.damageTypes(), armour);
        double taken = total(types);
        // Every type of damage there is is physical.
        double absorbed = Math.min(taken, target.left(Uses.Use.ABSORB, ctx.time()));
        Toll toll = new Toll(types, taken, absorbed, Math.max(0.0, target.hp() - (taken - absorbed)));
        answers.negating(target, toll.after(), ctx.time()).ifPresentOrElse(
                answer -> negate(params, ctx, target, answer, toll), () -> take(params, ctx, target, toll));
    }

    /** What a drawn blow would do: {@code after} is the hp it would leave. */
    private record Toll(Map<String, Part> types, double taken, double absorbed, double after) {
    }

    /** Nothing but the charge of {@code answer} is changed. */
    private void negate(Params params, EffectContext ctx, Entity target, Answer answer, Toll toll) {
        ctx.update(params.target(), _ -> target.spent(answer.use(), 1.0, ctx.time()));
        ctx.result(new Result(target.hp(), target.hp(), toll.taken(), toll.types(), null, List.of(answer.name())));
    }

    /** {@code target} takes the blow, then what answers it and what losing the hp brings. */
    private void take(Params params, EffectContext ctx, Entity target, Toll toll) {
        double before = target.hp();
        double after = toll.after();
        List<Answers.Retort> retorts = params.striker() != null && after < before && after > 0.0
                ? answers.retorts(target, params.striker(), ctx, this) : List.of();
        ctx.update(params.target(),
                _ -> left(spent(target, toll.absorbed(), retorts, ctx.time()), after, ctx.time()));
        ctx.result(new Result(before, after, toll.taken(), toll.types(),
                toll.absorbed() > 0.0 ? toll.absorbed() : null, names(retorts)));
        if (after < before && target instanceof Creature creature) {
            hurt(params, ctx, creature, (before - after) / before, after > 0.0);
        }
        retorts.forEach(retort -> ctx.triggerAs(params.target(), retort.call()));
        if (after <= 0.0) {
            ctx.trigger(die.call(new Die.Params(params.target())));
        }
    }

    /** {@code target} without what its shell {@code absorbed} and the charges of {@code retorts}. */
    private static Entity spent(Entity target, double absorbed, List<Answers.Retort> retorts, double time) {
        Entity spent = target.spent(Uses.Use.ABSORB, absorbed, time);
        for (Answers.Retort retort : retorts) {
            spent = spent.spent(retort.answer().use(), 1.0, time);
        }
        return spent;
    }

    /** The names of those that answered; null for none. */
    private static List<String> names(List<Answers.Retort> retorts) {
        return retorts.isEmpty() ? null : retorts.stream().map(retort -> retort.answer().name()).toList();
    }

    /** {@code target} left with {@code after} hp at {@code time}, from when a creature that lost any regains it. */
    private Entity left(Entity target, double after, double time) {
        return after < target.hp() && target instanceof Creature creature ? creature.struck(after, time)
                : target.withHp(after);
    }

    /**
     * What losing {@code fraction} of its hp triggers for {@code creature}: {@code bleed} if it has blood, then, if it
     * {@code lives} and has not found it, {@code discover-skill} of toughness.
     */
    private void hurt(Params params, EffectContext ctx, Creature creature, double fraction, boolean lives) {
        if (creature.bloodColor().isPresent()) {
            ctx.trigger(bleed.call(new Bleed.Params(params.target(), params.from(), fraction)));
        }
        if (lives && !creature.skills().containsKey(Progression.TOUGHNESS)) {
            ctx.trigger(discoverSkill.call(new DiscoverSkill.Params(params.target(), Progression.TOUGHNESS)));
        }
    }
}
