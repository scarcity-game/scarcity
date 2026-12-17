package com.pessimisticit.scarcity.combat;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.pessimisticit.scarcity.world.model.Attributes;
import com.pessimisticit.scarcity.world.model.Check;
import com.pessimisticit.scarcity.world.model.DamageTypes;
import com.pessimisticit.scarcity.world.model.Draws;
import com.pessimisticit.scarcity.world.model.Item;
import com.pessimisticit.scarcity.world.model.ItemPrototypes;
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
 * the thrower, not the projectile (there is no projectile entity). The damage is a gaussian with mean
 * {@link #THROWN_DAMAGE} × √(item kg) × the thrower's strength factor ({@link MeleeAttack#strengthFactor}) and sd
 * {@link MeleeAttack#DAMAGE_SD} of it, typed by the item's weapon, bludgeoning if it has none.
 */
public final class LineAttack implements Effect<LineAttack.Params> {

    /** The damage of a thrown 1 kg item at strength factor 1; a 30 g pebble thrown at strength 3 does about 1.4. */
    public static final double THROWN_DAMAGE = 5.0;

    private static final double GRAMS_PER_KILOGRAM = 1000.0;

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
            DamageRoll roll = DamageRoll.around(THROWN_DAMAGE * Math.sqrt(mass / GRAMS_PER_KILOGRAM)
                    * strengthFactor(params.source(), ctx));
            ctx.trigger(damage.call(Damage.Params.of(hit.entity(), from, roll, damageTypes(projectile))));
        }
        ctx.trigger(breakEffect.call(
                new Break.Params(point, mass, projectile.p(), projectile.item(), projectile.debris())));
    }

    /** The thrower's strength factor; 1 for one that is gone or has no attributes. */
    private static double strengthFactor(String source, AreaView areaView) {
        Attributes thrower = areaView.exists(source) ? areaView.peek(source).attributes() : null;
        return thrower == null ? 1.0 : MeleeAttack.strengthFactor(thrower.strength());
    }

    /** The types of the thrown item's weapon, else bludgeoning. */
    private static DamageTypes damageTypes(Projectile projectile) {
        Item item = ItemPrototypes.get(projectile.item().prototype());
        return item.weapon() == null ? DamageTypes.BLUDGEONING : item.weapon().damageTypes();
    }
}
