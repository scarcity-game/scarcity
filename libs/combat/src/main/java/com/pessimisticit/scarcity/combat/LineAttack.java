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
import com.pessimisticit.scarcity.world.model.rules.DiscoverSkill;
import com.pessimisticit.scarcity.world.model.rules.Effect;
import com.pessimisticit.scarcity.world.model.rules.EffectContext;
import com.pessimisticit.scarcity.world.model.rules.LogTag;
import com.pessimisticit.scarcity.world.model.rules.MessageType;
import com.pessimisticit.scarcity.world.model.rules.Noise;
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
 * {@link #THROWN_DAMAGE} × √(item kg) × the thrower's strength factor ({@link MeleeAttack#strengthFactor}) × its
 * {@code throwing} skill's factor ({@link MeleeAttack#skillFactor}) and sd {@link MeleeAttack#DAMAGE_SD} of it, typed by
 * the item's weapon, bludgeoning if it has none. The same factor divides the scatter's sd {@code spread}, so a
 * practised thrower aims truer; no draw is added. A thrower that is still there discovers {@code throwing} (a
 * {@code discover-skill} triggered before the damage) if it has not (docs/creatures.md, "Skills").
 */
public final class LineAttack implements Effect<LineAttack.Params> {

    /** The skill a throw discovers and uses. */
    public static final String THROWING = "throwing";

    /** The damage of a thrown 1 kg item at strength factor 1; a 30 g pebble thrown at strength 3 does about 1.4. */
    public static final double THROWN_DAMAGE = 5.0;

    private static final double GRAMS_PER_KILOGRAM = 1000.0;

    private final Effect<Damage.Params> damage;
    private final Effect<Break.Params> breakEffect;
    private final Effect<DiscoverSkill.Params> discoverSkill;
    private final Effect<Noise.Params> noise;

    public LineAttack(Effect<Damage.Params> damage, Effect<Break.Params> breakEffect,
            Effect<DiscoverSkill.Params> discoverSkill, Effect<Noise.Params> noise) {
        this.noise = noise;
        this.damage = damage;
        this.breakEffect = breakEffect;
        this.discoverSkill = discoverSkill;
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

    /**
     * {@code hit} is the entity met; {@code throwing} is the thrower's skill factor ({@link MeleeAttack#skillFactor}), 1
     * without the skill, and {@code scatter} the sd the scatter was drawn with: {@code spread / throwing}.
     */
    public record Result(double direction, double scatter, double throwing,
            @JsonInclude(JsonInclude.Include.ALWAYS) String hit, Position point) {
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
        double throwing = throwingFactor(params.source(), ctx);
        double scatter = params.spread() / throwing;
        double direction = aim + Draws.gaussian(ctx.random(), 0.0, scatter).value();
        double dx = Math.cos(direction);
        double dy = Math.sin(direction);
        RayCast.Hit hit = RayCast.first(ctx, from, dx, dy, 0.0, params.source());
        if (!(hit.t() >= 0.0 && Double.isFinite(hit.t()))) {
            throw new IllegalArgumentException("line-attack: no line from " + from + " at " + direction);
        }
        Position point = RayCast.along(from, dx, dy, hit.t());
        ctx.result(new Result(direction, scatter, throwing, hit.entity(), point));
        if (ctx.exists(params.source()) && !ctx.peek(params.source()).skills().containsKey(THROWING)) {
            ctx.trigger(discoverSkill.call(new DiscoverSkill.Params(params.source(), THROWING)));
        }
        Projectile projectile = params.projectile();
        double mass = Draws.vary(ctx.random(), projectile.state().at(from).mass(), Draws.VARIATION).value();
        if (hit.entity() != null) {
            DamageRoll roll = DamageRoll.around(thrownDamage(mass, strengthFactor(params.source(), ctx), throwing));
            ctx.trigger(damage.call(Damage.Params.of(hit.entity(), from, roll, damageTypes(projectile))));
        }
        ctx.trigger(breakEffect.call(
                new Break.Params(point, mass, projectile.p(), projectile.item(), projectile.debris())));
        double loudness = new Din(damageTypes(projectile)).hit() * Math.sqrt(mass / GRAMS_PER_KILOGRAM);
        ctx.trigger(noise.call(new Noise.Params(Noise.Kind.FIGHT, loudness, point, null, params.source())));
    }

    /** The mean damage of a thrown item of {@code grams}, with the thrower's factors. */
    static double thrownDamage(double grams, double strength, double throwing) {
        return THROWN_DAMAGE * Math.sqrt(grams / GRAMS_PER_KILOGRAM) * strength * throwing;
    }

    /** The thrower's {@code throwing} skill factor; 1 for one that is gone or has not discovered it. */
    private static double throwingFactor(String source, AreaView areaView) {
        return areaView.exists(source) ? MeleeAttack.skillFactor(areaView.peek(source).skill(THROWING)) : 1.0;
    }

    /** The thrower's strength factor; 1 for one that is gone or has no attributes. */
    private static double strengthFactor(String source, AreaView areaView) {
        Attributes thrower = areaView.exists(source) ? areaView.peek(source).attributes() : null;
        return thrower == null ? 1.0 : MeleeAttack.strengthFactor(thrower.strength());
    }

    /** The types of the thrown item's weapon, else bludgeoning. */
    private static DamageTypes damageTypes(Projectile projectile) {
        Item item = ItemPrototypes.get(projectile.item().prototype());
        return item.thrown() == null ? DamageTypes.BLUDGEONING : item.thrown().damageTypes();
    }
}
