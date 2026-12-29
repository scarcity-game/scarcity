package com.pessimisticit.scarcity.world.model.rules;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.pessimisticit.scarcity.world.model.Capacity;
import com.pessimisticit.scarcity.world.model.Check;
import com.pessimisticit.scarcity.world.model.Controller;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Heard;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.Shape;
import com.pessimisticit.scarcity.world.model.mob.Species;
import java.util.List;
import java.util.Objects;

/**
 * {@code noise}: something sounded (docs/actions.md, "Hearing"). Of the creatures that hear it, but the one that made
 * it, it triggers {@code hear} for each a user plays and tells each mob a service plays
 * ({@link EffectContext#heard}). It changes nothing, so it interrupts nobody, but a dormant mob that hears it wakes.
 * Deterministic.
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
     * @param voice what a mob's yell sounds like ({@link Species#voice}); null for a plain one, and any other noise
     */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Params(
            @JsonProperty(required = true) Kind kind,
            @JsonProperty(required = true) double loudness,
            @JsonProperty(required = true) Position from,
            Position to,
            String by,
            String voice) {

        public Params {
            Check.of("kind").required(kind);
            Check.of("loudness").positive(loudness);
            Check.of("from").required(from);
        }

        /** A noise of its kind's own sound. */
        public Params(Kind kind, double loudness, Position from, Position to, String by) {
            this(kind, loudness, from, to, by, null);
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
            return from.moved(dx, dy, along);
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
            if (ctx.playedByUser(id) && reaches(params, id, listener, ctx.time())) {
                ctx.trigger(hear.call(heard(params, id, ctx)));
            } else if (isMob(listener) && reaches(params, id, listener, ctx.time())) {
                ctx.heard(id, heard(params, listener.position(), ctx.time()));
            }
        });
    }

    /** Whether {@code listener} hears it, and didn't make it. */
    private static boolean reaches(Params params, String id, Entity listener, double time) {
        return !id.equals(params.by()) && listener.position() != null
                && new Hearing(listener, time).hears(params.loudnessAt(listener.position()));
    }

    /** Whether a service plays it and it keeps no area running: an npc, which does, is told nothing. */
    private static boolean isMob(Entity listener) {
        return listener.controller() instanceof Controller.Service && !listener.occupies();
    }

    private static Heard heard(Params params, Position at, double time) {
        return new Heard(params.kind(), params.loudnessAt(at), at.compassTo(params.nearestTo(at)), time);
    }

    private static Hear.Params heard(Params params, String id, EffectContext ctx) {
        Position at = ctx.peek(id).position();
        return new Hear.Params(id, params.kind(), params.loudnessAt(at), at.compassTo(params.nearestTo(at)),
                sees(params, id, ctx), params.voice());
    }

    /** Whether the listener perceives what made the noise, or, when nothing here did, the place it came from. */
    private static boolean sees(Params params, String id, EffectContext ctx) {
        Entity listener = ctx.peek(id);
        double vision = listener.vision() == null ? Double.POSITIVE_INFINITY
                : listener.changed(Capacity.VISION, listener.vision(), ctx.time());
        List<Shape.Polygon> walls = ctx.entities().values().stream()
                .map(Entity::hides).filter(Objects::nonNull).toList();
        Sight sight = new Sight(listener, vision, walls);
        return params.by() != null && ctx.exists(params.by()) ? sight.perceives(ctx.peek(params.by()))
                : sight.sees(params.nearestTo(listener.position()));
    }
}
