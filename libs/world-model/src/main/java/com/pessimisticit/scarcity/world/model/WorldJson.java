package com.pessimisticit.scarcity.world.model;


import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonTypeInfo;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Optional;
import java.util.stream.Collectors;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.DatabindException;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.MapperFeature;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.exc.InvalidTypeIdException;
import tools.jackson.databind.exc.MismatchedInputException;
import tools.jackson.databind.exc.UnrecognizedPropertyException;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

/**
 * The one JSON mapping of the model. Strict on input: scalars are not
 * coerced ({@code "1.0"} is not a number), every key must be one the model
 * knows (an unknown key is an error, never dropped), and every error is a
 * {@link WorldJsonException} that names the key. Optional values are left
 * out of the output, never written as {@code null}. There is one: {@link #MODEL}.
 */
public final class WorldJson {

    private static final String MISSING = "Missing required creator property";

    /**
     * The model's mapping. Every reading rule is set here, not left to the defaults: they are model
     * rules, and Jackson 3 changed some defaults (unknown keys were accepted).
     * Key order is Jackson's: the {@code @JsonPropertyOrder} keys first, then
     * the rest alphabetically (#246).
     */
    public static final WorldJson MODEL = new WorldJson(JsonMapper.builder()
            .enable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
            .disable(MapperFeature.ALLOW_COERCION_OF_SCALARS)
            .enable(DeserializationFeature.FAIL_ON_NULL_FOR_PRIMITIVES)
            .disable(DeserializationFeature.ACCEPT_FLOAT_AS_INT)
            .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
            .changeDefaultPropertyInclusion(incl -> JsonInclude.Value.construct(JsonInclude.Include.NON_NULL,
                    JsonInclude.Include.NON_NULL))
            .build());

    private final ObjectMapper mapper;

    private WorldJson(ObjectMapper mapper) {
        this.mapper = mapper;
    }

    /**
     * The value as a tree, read back from its JSON text, so numbers have the
     * node types a parser gives ({@code 8812} is an int node, not a long one)
     * and the tree equals the same JSON read from the database.
     */
    public JsonNode toTree(Object value) {
        try {
            return mapper.readTree(toJson(value));
        } catch (JacksonException e) {
            throw new IllegalStateException("cannot read back " + value.getClass().getSimpleName(), e);
        }
    }

    /** JSON text as a tree, read with the model's rules (one value, nothing after it). */
    public JsonNode readTree(String json) {
        return mapper.readTree(json);
    }

    /** {@link #toTree} of a value that maps to a JSON object (a record). */
    public ObjectNode toObject(Object value) {
        if (toTree(value) instanceof ObjectNode object) {
            return object;
        }
        throw new IllegalArgumentException(value.getClass().getSimpleName() + " is not a JSON object");
    }

    public String toJson(Object value) {
        try {
            return mapper.writeValueAsString(value);
        } catch (JacksonException e) {
            throw new IllegalStateException("cannot write " + value.getClass().getSimpleName(), e);
        }
    }

    public <T> T fromJson(JsonNode tree, Class<T> type) {
        return fromJson(tree, type, type.getSimpleName());
    }

    /**
     * Like {@link #fromJson(JsonNode, Class)}, with {@code what} in place of
     * the record's name in the message: {@code "step params at 'to': x: required"}.
     */
    public <T> T fromJson(JsonNode tree, Class<T> type, String what) {
        try {
            return checked(type.cast(mapper.treeToValue(tree, type)));
        } catch (JacksonException | IllegalArgumentException | ClassCastException e) {
            throw invalid(what, e);
        }
    }

    public <T> T fromJson(String json, Class<T> type) {
        try {
            return checked(type.cast(mapper.readValue(json, type)));
        } catch (JacksonException | IllegalArgumentException | ClassCastException e) {
            throw invalid(type.getSimpleName(), e);
        }
    }

    /**
     * The classpath resource {@code path} (from the root: {@code /factions.json}) read as a {@code type}, by the
     * same rules as {@link #fromJson(String, Class)}.
     *
     * @throws IllegalStateException if there is no such resource
     */
    public <T> T fromResource(String path, Class<T> type) {
        return findResource(path, type).orElseThrow(() -> new IllegalStateException("missing resource " + path));
    }

    /** As {@link #fromResource}; empty if there is no such resource. */
    <T> Optional<T> findResource(String path, Class<T> type) {
        try (InputStream in = WorldJson.class.getResourceAsStream(path)) {
            return in == null ? Optional.empty()
                    : Optional.of(fromJson(new String(in.readAllBytes(), StandardCharsets.UTF_8), type));
        } catch (IOException e) {
            throw new UncheckedIOException(path, e);
        }
    }

    /** A resource read as its own class skips the deserializer that validates; check it here (twice is harmless). */
    private static <T> T checked(T value) {
        if (value instanceof Resource resource) {
            resource.validate();
        }
        return value;
    }

    private static WorldJsonException invalid(String what, Exception error) {
        String path = error instanceof DatabindException databind ? pathOf(databind) : "";
        String where = path.isEmpty() ? "" : " at '" + path + "'";
        return new WorldJsonException(what + where + ": " + detail(error, path), path, error);
    }

    private static String pathOf(DatabindException error) {
        return error.getPath().stream()
                .map(ref -> ref.getPropertyName() != null ? ref.getPropertyName() : String.valueOf(ref.getIndex()))
                .collect(Collectors.joining("."));
    }

    private static String detail(Exception error, String path) {
        if (error instanceof InvalidTypeIdException typeId) {
            return unknownKind(typeId);
        }
        if (error instanceof UnrecognizedPropertyException unrecognized) {
            return unrecognized.getPropertyName() + ": unknown key";
        }
        if (error instanceof MismatchedInputException mismatched
                && mismatched.getOriginalMessage().startsWith(MISSING)) {
            return path.substring(path.lastIndexOf('.') + 1) + ": required";
        }
        Throwable cause = error.getCause();
        if (cause instanceof IllegalArgumentException) {
            return cause.getMessage();
        }
        return error instanceof JacksonException jackson ? jackson.getOriginalMessage() : error.getMessage();
    }

    private static String unknownKind(InvalidTypeIdException error) {
        JsonTypeInfo info = error.getBaseType().getRawClass().getAnnotation(JsonTypeInfo.class);
        String key = info == null ? "type id" : info.property();
        return error.getTypeId() == null
                ? key + ": required"
                : key + ": unknown " + error.getBaseType().getRawClass().getSimpleName()
                        + " '" + error.getTypeId() + "'";
    }
}
