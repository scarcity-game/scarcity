package com.pessimisticit.scarcity.world.model.rules;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.pessimisticit.scarcity.world.model.Check;
import com.pessimisticit.scarcity.world.model.Draws;
import com.pessimisticit.scarcity.world.model.WorldJson;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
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
public record Ageing(String into, @JsonProperty(required = true) Spawn.Interval after) {

    private static final Map<String, Ageing> STANDARD = load();

    public Ageing {
        into = into == null ? null : Check.text(into, "into");
        Check.required(after, "after");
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

    /** Draws how long this stage lasts, recorded in {@code ctx} as {@code wait}. */
    public double drawWait(EffectContext ctx) {
        return ctx.draw("wait", Draws.truncatedGaussian(
                ctx.random(), after.mean(), after.sd(), after.min(), after.max())).value();
    }

    private static Map<String, Ageing> load() {
        String path = "/ageing.json";
        try (InputStream in = Ageing.class.getResourceAsStream(path)) {
            if (in == null) {
                throw new IllegalStateException("missing resource " + path);
            }
            Map<String, Ageing> read = WorldJson.fromJson(
                    new String(in.readAllBytes(), StandardCharsets.UTF_8), File.class).ageing();
            return Collections.unmodifiableMap(new LinkedHashMap<>(read));
        } catch (IOException e) {
            throw new UncheckedIOException(path, e);
        }
    }
}
