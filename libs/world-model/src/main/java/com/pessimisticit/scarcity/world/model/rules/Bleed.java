package com.pessimisticit.scarcity.world.model.rules;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.pessimisticit.scarcity.world.model.BloodColor;
import com.pessimisticit.scarcity.world.model.Check;
import com.pessimisticit.scarcity.world.model.Creature;
import com.pessimisticit.scarcity.world.model.Draws;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Material;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.Stain;

/**
 * {@code bleed}: {@code target}, a creature with a {@code bloodColor}, lost {@code fraction} of its hp
 * to a blow from {@code from} (docs/action-types.md, "Blood"). It splatters when {@code fraction} is
 * higher than a {@code threshold} draw, a gaussian with mean {@link #THRESHOLD_MEAN} and sd
 * {@link #THRESHOLD_SD}; the gap between them, {@code fraction - threshold}, is how much blood. The
 * spray's direction is a gaussian about the line from {@code from} through the target (uniform when
 * they are the same point), and its distance from the target's edge a gaussian whose mean grows with
 * the gap. A ray along it from the edge stops at the first obstacle within the distance: blood on a
 * wall there is {@code on} the wall; otherwise it lands on the floor where the ray stopped. Its
 * radius is drawn about the target's, scaled by the gap. The blood starts its {@code age}.
 */
public final class Bleed implements Effect<Bleed.Params> {

    public static final Bleed INSTANCE = new Bleed();

    /** The threshold draw's mean: the fraction of its hp a creature must lose, on average, to splatter. */
    public static final double THRESHOLD_MEAN = 0.25;

    /** The threshold draw's sd. */
    public static final double THRESHOLD_SD = 0.1;

    /** The spray direction's sd, in radians, about the line of the blow. */
    public static final double SPRAY_SD = 0.4;

    /** The spray distance's mean per unit of gap, from the target's edge. */
    public static final double REACH = 2.0;

    /** The spray distance's sd, as a fraction of its mean. */
    public static final double REACH_SD = 0.25;

    /** The blood's radius at a gap of 0, as a fraction of the target's radius. */
    public static final double SIZE_BASE = 0.3;

    /** How much the blood's radius grows per unit of gap, as a fraction of the target's radius. */
    public static final double SIZE_GROWTH = 1.0;

    private Bleed() {
    }

    public record Params(
            @JsonProperty(required = true) String target,
            @JsonProperty(required = true) Position from,
            @JsonProperty(required = true) double fraction) {
        public Params {
            Check.text(target, "target");
            Check.required(from, "from");
            Check.probability(fraction, "fraction");
        }
    }

    /** No splatter: the threshold was not beaten. */
    public record Clean(double threshold) {
    }

    /** A splatter: {@code blood} is the stain's id, {@code on} the wall it is on (null: the floor). */
    public record Splatter(
            double threshold, double gap, String blood,
            @JsonInclude(JsonInclude.Include.ALWAYS) String on, Position at, double lasts) {
    }

    /** The result when there was nobody to bleed. */
    public record Skipped(String skipped) {
    }

    private record Spray(Position at, double direction, String wall) {
    }

    @Override
    public String name() {
        return "bleed";
    }

    @Override
    public Class<Params> params() {
        return Params.class;
    }

    @Override
    public LogTag logTag(Params params, AreaView areaView, String source) {
        return MessageType.EVENT.tag();
    }

    @Override
    public void run(Params params, EffectContext ctx) {
        Entity target = ctx.exists(params.target()) ? ctx.peek(params.target()) : null;
        if (!(target instanceof Creature creature) || creature.bloodColor().isEmpty()) {
            ctx.result(new Skipped(target == null ? "gone" : "no blood"));
            return;
        }
        double threshold = ctx.draw("threshold", Draws.gaussian(ctx.random(), THRESHOLD_MEAN, THRESHOLD_SD)).value();
        if (params.fraction() <= threshold) {
            ctx.result(new Clean(threshold));
            return;
        }
        double gap = params.fraction() - threshold;
        Spray spray = spray(ctx, creature, params, gap);
        double radius = ctx.draw("radius", Draws.vary(ctx.random(),
                creature.radius() * (SIZE_BASE + SIZE_GROWTH * gap), Draws.VARIATION)).value();
        BloodColor color = creature.bloodColor().orElseThrow();
        String blood = ctx.create(ctx.areaId(), Stain.at(Stain.BLOOD, color, spray.at(), radius, spray.direction(), spray.wall()));
        double lasts = Ageing.of(Stain.BLOOD).map(a -> Age.start(ctx, blood, a)).orElse(0.0);
        ctx.result(new Splatter(threshold, gap, blood, spray.wall(), spray.at(), lasts));
    }

    /** Where the blood lands: drawn direction and distance, then a ray from the target's edge. */
    private static Spray spray(EffectContext ctx, Creature target, Params params, double gap) {
        Position centre = target.position();
        double direction = aim(ctx, params.from(), centre);
        double mean = REACH * gap;
        double distance = ctx.draw("distance", Draws.truncatedGaussian(
                ctx.random(), mean, REACH_SD * mean, 0.0, 2.0 * mean)).value();
        double dx = Math.cos(direction);
        double dy = Math.sin(direction);
        Position edge = RayCast.along(centre, dx, dy, target.radius());
        RayCast.Hit hit = RayCast.first(ctx, edge, dx, dy, 0.0, params.target());
        if (hit.t() > distance) {
            return new Spray(RayCast.along(edge, dx, dy, distance), direction, null);
        }
        Position at = RayCast.along(edge, dx, dy, Math.max(0.0, hit.t()));
        boolean wall = Material.WALL.equals(ctx.peek(hit.entity()).prototype());
        return new Spray(at, direction, wall ? hit.entity() : null);
    }

    /** The spray's direction: a gaussian about the line from {@code from} through the target, or uniform. */
    private static double aim(EffectContext ctx, Position from, Position centre) {
        if (from.equals(centre)) {
            return ctx.draw("direction", Draws.uniform(ctx.random(), -Math.PI, Math.PI)).value();
        }
        double line = Math.atan2(centre.y() - from.y(), centre.x() - from.x());
        return ctx.draw("direction", Draws.gaussian(ctx.random(), line, SPRAY_SD)).value();
    }
}
