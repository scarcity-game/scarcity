package com.pessimisticit.scarcity.world.model;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.function.Function;

/** Reads a prototype's JSON file from the classpath, for {@link Prototypes} and {@link ItemPrototypes}. */
final class PrototypeFiles {

    private PrototypeFiles() {
    }

    /**
     * The prototype {@code prototype}, read from the resource {@code path} of {@code owner} as a {@code type}.
     *
     * @param kind  what the file is called in messages: {@code prototype} or {@code item prototype}
     * @param nameOf the prototype name the file says it is
     * @throws IllegalArgumentException if the name is not a prototype name or there is no such file
     * @throws IllegalStateException    if the file says another name
     */
    static <T> T read(Class<?> owner, String path, String kind, String prototype, Class<T> type,
            Function<T, String> nameOf) {
        if (!prototype.matches("[a-z][a-z0-9-]*")) {
            throw new IllegalArgumentException("prototype: not a prototype name: " + prototype);
        }
        try (InputStream in = owner.getResourceAsStream(path)) {
            if (in == null) {
                throw new IllegalArgumentException("prototype: unknown " + kind + " '" + prototype + "'");
            }
            T value = WorldJson.fromJson(new String(in.readAllBytes(), StandardCharsets.UTF_8), type);
            if (!prototype.equals(nameOf.apply(value))) {
                throw new IllegalStateException(kind + " file " + prototype + ".json says " + nameOf.apply(value));
            }
            return value;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
