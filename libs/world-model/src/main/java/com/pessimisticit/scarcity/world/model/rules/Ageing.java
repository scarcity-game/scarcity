package com.pessimisticit.scarcity.world.model.rules;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.pessimisticit.scarcity.world.model.ActionSpec;
import com.pessimisticit.scarcity.world.model.Check;
import com.pessimisticit.scarcity.world.model.Draw;
import com.pessimisticit.scarcity.world.model.Draws;
import com.pessimisticit.scarcity.world.model.WorldJson;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/**
 * How one stage of something that ages ({@link com.pessimisticit.scarcity.world.model.Ageable})
 * moves on (docs/action-types.md, "Ageing"): after a wait drawn from {@code after} (seconds of game
 * time), it becomes {@code into}, another prototype of its class, or is gone when {@code into} is
 * null. The standard stages are {@code /ageing.json}, keyed by prototype; a prototype it doesn't
 * list stays as it is.
 */
public record Ageing(String into, @JsonProperty(required = true) Interval after) {

    private static final Map<String, Ageing> STANDARD = load();

    /**
     * The wait: a gaussian {@code mean}, {@code sd}, truncated to [{@code min}, {@code max}), in seconds, so
     * {@code min} > 0.
     */
    public record Interval(
            @JsonProperty(required = true) double mean,
            @JsonProperty(required = true) double sd,
            @JsonProperty(required = true) double min,
            @JsonProperty(required = true) double max) {
        public Interval {
            Check.of("mean").finite(mean);
            Check.of("sd").positive(sd);
            Check.of("min").positive(min);
            new Draw.Truncate(min, max);
        }

        /** One wait, in seconds. */
        double draw(Draws draws) {
            return draws.truncatedGaussian(mean, sd, min, max).value();
        }
    }

    public Ageing {
        into = Check.of("into").optionalText(into);
        Check.of("after").required(after);
    }

    /** The file's shape: {@code {"ageing": {prototype: {"into", "after": {mean, sd, min, max}}}}}. */
    record File(@JsonProperty(required = true) Map<String, Ageing> ageing) {
    }

    /** How {@code prototype} ages; empty when it doesn't. */
    public static Optional<Ageing> of(String prototype) {
        return Optional.ofNullable(STANDARD.get(prototype));
    }

    /** Every prototype that ages, and how, in the file's order. */
    public static Map<String, Ageing> standard() {
        return STANDARD;
    }

    /** Draws how long this stage lasts (not logged: only strike draws are, AGENTS.md "Randomness"). */
    public double drawWait(EffectContext ctx) {
        return after.draw(ctx.draws());
    }

    /** Draws how long {@code entity}'s stage lasts, starts its {@code age}, and returns the wait. */
    public double start(EffectContext ctx, String entity) {
        double wait = drawWait(ctx);
        ctx.startAction(entity, new ActionSpec(Age.NAME, WorldJson.MODEL.toObject(new Age.Params(wait))));
        return wait;
    }

    private static Map<String, Ageing> load() {
        return Collections.unmodifiableMap(
                new LinkedHashMap<>(WorldJson.MODEL.fromResource("/ageing.json", File.class).ageing()));
    }
}
