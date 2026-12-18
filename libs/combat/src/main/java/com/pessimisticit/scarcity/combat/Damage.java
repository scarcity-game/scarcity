package com.pessimisticit.scarcity.combat;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.pessimisticit.scarcity.world.model.Check;
import com.pessimisticit.scarcity.world.model.Creature;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Draw;
import com.pessimisticit.scarcity.world.model.Draws;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.rules.AreaView;
import com.pessimisticit.scarcity.world.model.rules.Bleed;
import com.pessimisticit.scarcity.world.model.rules.Die;
import com.pessimisticit.scarcity.world.model.rules.Effect;
import com.pessimisticit.scarcity.world.model.rules.EffectContext;
import com.pessimisticit.scarcity.world.model.rules.LogTag;
import com.pessimisticit.scarcity.world.model.rules.MessageType;

/**
 * {@code damage}: lowers the target's {@code hp} by a gaussian draw
 * truncated to [{@code min}, {@code max}), not below 0. A target left at 0
 * is dead: the effect triggers {@code die} of it, in the same advance, which leaves its corpse.
 * {@code from} is where the blow came from (the striker, the line attack's start): a creature with a
 * {@code bloodColor} that lost hp first triggers {@code bleed}, with the fraction of its hp it lost.
 * {@code damageTypes} is how the blow splits by type; nothing mitigates by it yet (#1482). A target that is gone or
 * has no {@code hp} is skipped, with no draw.
 */
public final class Damage implements Effect<Damage.Params> {

    public static final Damage INSTANCE = new Damage(Bleed.INSTANCE, Die.INSTANCE);

    private final Effect<Bleed.Params> bleed;
    private final Effect<Die.Params> die;

    public Damage(Effect<Bleed.Params> bleed, Effect<Die.Params> die) {
        this.bleed = bleed;
        this.die = die;
    }

    public record Params(
            @JsonProperty(required = true) String target,
            @JsonProperty(required = true) Position from,
            @JsonProperty(required = true) double mean,
            @JsonProperty(required = true) double sd,
            @JsonProperty(required = true) double min,
            @JsonProperty(required = true) double max,
            @JsonProperty(required = true) DamageTypes damageTypes) {
        public Params {
            Check.text(target, "target");
            Check.required(from, "from");
            new DamageRoll(mean, sd, min, max);
            Check.required(damageTypes, "damageTypes");
        }

        public static Params of(String target, Position from, DamageRoll roll, DamageTypes damageTypes) {
            return new Params(target, from, roll.mean(), roll.sd(), roll.min(), roll.max(), damageTypes);
        }
    }

    /** The result when the target's hp changed. */
    public record Result(double hpBefore, double hpAfter) {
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

    @Override
    public void run(Params params, EffectContext ctx) {
        Entity target = ctx.exists(params.target()) ? ctx.peek(params.target()) : null;
        if (target == null || !target.damageable()) {
            ctx.result(new Skipped("no hp"));
            return;
        }
        Draw.Gaussian draw = ctx.draw("damage", Draws.truncatedGaussian(
                ctx.random(), params.mean(), params.sd(), params.min(), params.max()));
        double before = target.hp();
        double after = Math.max(0.0, before - draw.value());
        ctx.update(params.target(), entity -> entity.withHp(after));
        ctx.result(new Result(before, after));
        if (after < before && target instanceof Creature creature && creature.bloodColor().isPresent()) {
            ctx.trigger(bleed.call(new Bleed.Params(params.target(), params.from(), (before - after) / before)));
        }
        if (after <= 0.0) {
            ctx.trigger(die.call(new Die.Params(params.target())));
        }
    }
}
