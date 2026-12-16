package com.pessimisticit.scarcity.combat;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.pessimisticit.scarcity.world.model.Check;
import com.pessimisticit.scarcity.world.model.Draws;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.rules.AreaView;
import com.pessimisticit.scarcity.world.model.rules.Break;
import com.pessimisticit.scarcity.world.model.rules.Effect;
import com.pessimisticit.scarcity.world.model.rules.EffectContext;
import com.pessimisticit.scarcity.world.model.rules.LogTag;
import com.pessimisticit.scarcity.world.model.rules.MessageType;
import com.pessimisticit.scarcity.world.model.rules.RayCast;

/**
 * {@code line-attack}: aims from {@code from} at the point {@code at}, adds
 * a gaussian scatter (sd {@code spread}, radians) and follows the line to
 * the nearest obstacle other than {@code source} (an entity with a shape
 * that doesn't overlap; in an enclosed area there is always one, a wall if
 * nothing nearer). The projectile gets there at once: it {@code damage}s
 * what the line met (from {@code from}), then lands where the line stopped and may
 * {@code break}. All of it is the source's doing, so the damage's source is
 * the thrower, not the projectile (there is no projectile entity).
 */
public final class LineAttack implements Effect<LineAttack.Params> {

    private final Effect<Damage.Params> damage;
    private final Effect<Break.Params> breakEffect;

    public LineAttack(Effect<Damage.Params> damage, Effect<Break.Params> breakEffect) {
        this.damage = damage;
        this.breakEffect = breakEffect;
    }

    public record Params(
            @JsonProperty(required = true) String source,
            @JsonProperty(required = true) Position from,
            @JsonProperty(required = true) Position at,
            @JsonProperty(required = true) double spread,
            @JsonProperty(required = true) Projectile projectile) {
        public Params {
            Check.text(source, "source");
            Check.required(from, "from");
            Check.required(at, "at");
            if (at.equals(from)) {
                throw new IllegalArgumentException("at: must differ from 'from' " + from);
            }
            Check.nonNegative(spread, "spread");
            Check.required(projectile, "projectile");
        }
    }

    /** {@code hit} is the entity met. */
    public record Result(double direction, @JsonInclude(JsonInclude.Include.ALWAYS) String hit, Position point) {
    }

    @Override
    public String name() {
        return "line-attack";
    }

    @Override
    public Class<Params> params() {
        return Params.class;
    }

    @Override
    public LogTag logTag(Params params, AreaView areaView, String source) {
        return MessageType.ATTACK.involving(areaView, params.source());
    }

    @Override
    public void run(Params params, EffectContext ctx) {
        Position from = params.from();
        double aim = Math.atan2(params.at().y() - from.y(), params.at().x() - from.x());
        double direction = aim + Draws.gaussian(ctx.random(), 0.0, params.spread()).value();
        double dx = Math.cos(direction);
        double dy = Math.sin(direction);
        RayCast.Hit hit = RayCast.first(ctx, from, dx, dy, 0.0, params.source());
        if (!(hit.t() >= 0.0 && Double.isFinite(hit.t()))) {
            throw new IllegalArgumentException("line-attack: no line from " + from + " at " + direction);
        }
        Position point = RayCast.along(from, dx, dy, hit.t());
        ctx.result(new Result(direction, hit.entity(), point));
        Projectile projectile = params.projectile();
        double mass = Draws.vary(ctx.random(), projectile.state().at(from).mass(), Draws.VARIATION).value();
        if (hit.entity() != null) {
            ctx.trigger(damage.call(Damage.Params.of(hit.entity(), from, projectile.damageRoll())));
        }
        ctx.trigger(breakEffect.call(
                new Break.Params(point, mass, projectile.p(), projectile.item(), projectile.debris())));
    }
}
