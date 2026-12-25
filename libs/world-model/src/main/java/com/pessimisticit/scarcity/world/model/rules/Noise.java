package com.pessimisticit.scarcity.world.model.rules;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.pessimisticit.scarcity.world.model.Check;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.Shape;
import java.util.List;

/**
 * {@code noise}: something sounded (docs/actions.md, "Hearing"). Triggers {@code hear} for each creature a user plays
 * that hears it, but the one that made it. It changes nothing, so it interrupts nobody. Deterministic.
 */
public final class Noise implements Effect<Noise.Params> {

    public static final Noise INSTANCE = new Noise(new Hear(DiscoverSkill.INSTANCE));

    /** What it sounds like. */
    public enum Kind {
        @JsonProperty("step") STEP,
        @JsonProperty("fight") FIGHT,
        @JsonProperty("yell") YELL
    }

    /**
     * A noise.
     *
     * @param loudness how loud it is a metre away
     * @param from where it sounds, or where the leg that was walked begins
     * @param to where that leg ends; null: it sounds at {@code from} alone
     * @param by the entity that made it; null for none
     */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Params(
            @JsonProperty(required = true) Kind kind,
            @JsonProperty(required = true) double loudness,
            @JsonProperty(required = true) Position from,
            Position to,
            String by) {

        public Params {
            Check.required(kind, "kind");
            Check.positive(loudness, "loudness");
            Check.required(from, "from");
        }

        /** The place it sounds at that is nearest to {@code place}. */
        Position nearestTo(Position place) {
            if (to == null) {
                return from;
            }
            double dx = to.x() - from.x();
            double dy = to.y() - from.y();
            double length2 = dx * dx + dy * dy;
            double along = length2 == 0.0 ? 0.0
                    : Math.clamp(((place.x() - from.x()) * dx + (place.y() - from.y()) * dy) / length2, 0.0, 1.0);
            return RayCast.along(from, dx, dy, along);
        }

        /** How loud it is at {@code place}: it falls with the square of the distance, from a metre away on. */
        public double loudnessAt(Position place) {
            double distance = Math.max(1.0, nearestTo(place).distanceTo(place));
            return loudness / (distance * distance);
        }
    }

    private final Effect<Hear.Params> hear;

    public Noise(Effect<Hear.Params> hear) {
        this.hear = hear;
    }

    @Override
    public String name() {
        return "noise";
    }

    @Override
    public Class<Params> params() {
        return Params.class;
    }

    @Override
    public LogTag logTag(Params params, AreaView areaView, String source) {
        return MessageType.NOISE.tag();
    }

    @Override
    public void run(Params params, EffectContext ctx) {
        ctx.entities().forEach((id, listener) -> {
            if (ctx.playedByUser(id) && !id.equals(params.by()) && listener.position() != null
                    && new Hearing(listener).hears(params.loudnessAt(listener.position()))) {
                ctx.trigger(hear.call(heard(params, id, ctx)));
            }
        });
    }

    private static Hear.Params heard(Params params, String id, EffectContext ctx) {
        Position at = ctx.peek(id).position();
        return new Hear.Params(id, params.kind(), params.loudnessAt(at), at.compassTo(params.nearestTo(at)),
                sees(params, id, ctx));
    }

    /** Whether the listener perceives what made the noise, or, when nothing here did, the place it came from. */
    private static boolean sees(Params params, String id, EffectContext ctx) {
        Entity listener = ctx.peek(id);
        double vision = listener.vision() == null ? Double.POSITIVE_INFINITY : listener.vision();
        List<Shape.Polygon> walls = ctx.entities().values().stream()
                .filter(entity -> !entity.overlap() && entity.shape() instanceof Shape.Polygon)
                .map(wall -> (Shape.Polygon) wall.shape()).toList();
        Sight sight = new Sight(listener, vision, walls);
        return params.by() != null && ctx.exists(params.by()) ? sight.perceives(ctx.peek(params.by()))
                : sight.sees(params.nearestTo(listener.position()));
    }
}
