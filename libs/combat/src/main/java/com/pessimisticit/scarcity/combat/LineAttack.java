package com.pessimisticit.scarcity.combat;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.pessimisticit.scarcity.world.model.Check;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Item;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.rules.AreaView;
import com.pessimisticit.scarcity.world.model.rules.Break;
import com.pessimisticit.scarcity.world.model.rules.DiscoverSkill;
import com.pessimisticit.scarcity.world.model.rules.Effect;
import com.pessimisticit.scarcity.world.model.rules.EffectContext;
import com.pessimisticit.scarcity.world.model.rules.LogTag;
import com.pessimisticit.scarcity.world.model.rules.MessageType;
import com.pessimisticit.scarcity.world.model.rules.Noise;
import com.pessimisticit.scarcity.world.model.rules.Settle;
import java.util.List;

/**
 * {@code line-attack}: {@code item}, one of it, leaves {@code source} and flies at {@code target} at once. It hits as
 * a blow does ({@link Attack}: the same odds, with the {@code throwing} skill), and a target with no hp is always hit
 * and takes nothing. The damage is that of {@link Missile#weapon}. Hit or miss, the item comes to rest at the
 * target's near edge, where it {@code settle}s, or may {@code break}, and is heard ({@code noise}). Creatures on the
 * way are passed by.
 */
public final class LineAttack implements Effect<LineAttack.Params> {

    public static final String NAME = "line-attack";

    /** The skill a throw discovers and uses. */
    public static final String THROWING = "throwing";

    /** The damage of a thrown 1 kg item before attributes; a 30 g pebble thrown by a starting human does about 1.5. */
    public static final double THROWN_DAMAGE = 5.0;

    private final Attack attack;
    private final Effect<Settle.Params> settle;
    private final Effect<Break.Params> breakEffect;
    private final Effect<Noise.Params> noise;

    public LineAttack(Effect<Damage.Params> damage, Effect<DiscoverSkill.Params> discoverSkill,
            Effect<Settle.Params> settle, Effect<Break.Params> breakEffect, Effect<Noise.Params> noise) {
        this.attack = new Attack(damage, discoverSkill, Procs.STANDARD, false);
        this.settle = settle;
        this.breakEffect = breakEffect;
        this.noise = noise;
    }

    /** {@code item} is the id of a throwable item that {@code source} carries, or of a stack of them. */
    public record Params(
            @JsonProperty(required = true) String source,
            @JsonProperty(required = true) String target,
            @JsonProperty(required = true) String item) {
        public Params {
            Check.of("source").text(source);
            Check.of("target").text(target);
            Check.of("item").text(item);
        }
    }

    /**
     * Both sides of the odds and the force a hit would have, null for a target with no hp; the entity {@code hit},
     * null for a miss, which is {@code dodged} if it would have hit but for a dodge; whether the hit was
     * {@code crushing}, and the names of the {@code procs} it set off, null for none; the {@code point} where it came
     * to rest; and the name of what was {@code thrown}.
     */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Result(MeleeAttack.Accuracy accuracy, MeleeAttack.Evasion evasion, MeleeAttack.Force force,
            @JsonInclude(JsonInclude.Include.ALWAYS) String hit, Boolean dodged, Boolean crushing,
            List<String> procs, Position point, String thrown) {
    }

    @Override
    public String name() {
        return NAME;
    }

    @Override
    public Class<Params> params() {
        return Params.class;
    }

    @Override
    public LogTag logTag(Params params, AreaView areaView, String source) {
        return MessageType.ATTACK.involving(areaView, params.source(), params.target());
    }

    @Override
    public void run(Params params, EffectContext ctx) {
        Item held = ctx.peekItem(params.item());
        Item thrown = held.single();
        held.withoutSingle().ifPresentOrElse(left -> ctx.updateItem(params.item(), left),
                () -> ctx.destroyItem(params.item()));
        Entity target = ctx.peek(params.target());
        Missile missile = new Missile(ctx.peek(params.source()).affected(ctx.time()), thrown);
        Position point = landing(missile.thrower().position(), target);
        if (target.damageable()) {
            Attack.Outcome outcome = attack.run(params.source(), params.target(), missile.weapon(), ctx);
            MeleeAttack.Blow blow = outcome.blow();
            ctx.result(new Result(blow.accuracy(), blow.evasion(), blow.force(),
                    outcome.hit() ? params.target() : null, outcome.dodged(), outcome.crushing(),
                    outcome.procs(), point, thrown.name()));
        } else {
            ctx.result(new Result(null, null, null, params.target(), null, null, null, point,
                    thrown.name()));
        }
        Item.Breakage breakage = thrown.breakage();
        ctx.trigger(breakage == null ? settle.call(new Settle.Params(point, thrown))
                : breakEffect.call(new Break.Params(point, breakage.chance(), thrown, breakage.debris())));
        ctx.trigger(noise.call(new Noise.Params(Noise.Kind.FIGHT, missile.loudness(), point, null, params.source())));
    }

    /** The point of {@code target}'s edge nearest to {@code from}; {@code from} itself when they touch. */
    private static Position landing(Position from, Entity target) {
        double distance = from.distanceTo(target.position());
        double gap = distance - target.radius();
        return gap <= 0 ? from : from.plus(from.vectorTo(target.position()), gap / distance);
    }
}
