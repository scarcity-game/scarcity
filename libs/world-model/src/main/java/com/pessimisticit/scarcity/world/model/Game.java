package com.pessimisticit.scarcity.world.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.Duration;
import java.time.Instant;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/**
 * A {@code game} (docs/games.md, "Games"): its {@code name}, the {@code seed} a generated game
 * was made from (null on a hand-built one), and its {@code materialPatterns}, the wall pattern
 * every area of the game draws each material with ("Materials"): a {@link Materials} name to one
 * of that material's {@code patterns}. A seeded game's map is {@link MaterialPatterns#draw} of its
 * seed. The map is never null; empty (absent in JSON) when the game has none, and a client then
 * uses {@code content/sprites}' {@code materials}. Its children are its areas.
 *
 * <p>Its {@code status} ({@link GameStatus}, "Game status"; #503) says whether it can be played:
 * {@code open} when made, absent in JSON read as {@code open}. {@code statusAt} is the wall time the
 * status was set (absent: since the game was made; on an archived game, when it was closed), and
 * {@code closedBecause} why a closed or archived game was closed. {@code owner} is the user who made the game ({@link Owner}, #572); null on a
 * game a seeder or a service made.
 *
 * <p>A stored map that no longer fits the catalogue (a material removed, a pattern no longer
 * allowed) is not an error: it is made again, from the seed, or each material's first pattern
 * without one ({@link #remade()}), and written so the next time the game is.
 */
@StoredResource
public final class Game extends Resource {

    @JsonProperty(required = true)
    private String name;
    private GameSeed seed;
    @JsonInclude(JsonInclude.Include.NON_EMPTY)
    private Map<String, String> materialPatterns;
    @JsonInclude(JsonInclude.Include.NON_EMPTY)
    private Map<String, Faction> factions;
    private GameStatus status;
    private Instant statusAt;
    private ClosedBecause closedBecause;
    private GameResult result;
    private Owner owner;
    @JsonIgnore
    private boolean remade;

    /** For Jackson. */
    private Game() {
    }

    /** A game with no seed and no material patterns of its own. */
    public Game(String name) {
        this(name, null, Map.of());
    }

    /** A generated game: its material patterns are drawn from {@code seed}. */
    public Game(String name, GameSeed seed) {
        this(name, Check.required(seed, "seed"), MaterialPatterns.draw(seed.value()).patterns());
    }

    /**
     * A hand-built game with these material patterns, which must fit the catalogue.
     *
     * @throws IllegalArgumentException naming {@code materialPatterns} if one doesn't
     */
    public Game(String name, Map<String, String> materialPatterns) {
        this(name, null, checked(materialPatterns));
    }

    private Game(String name, GameSeed seed, Map<String, String> materialPatterns) {
        this.name = name;
        this.seed = seed;
        this.materialPatterns = materialPatterns;
        validate();
    }

    @Override
    public ResourceKind resourceKind() {
        return ResourceKind.GAME;
    }

    public String name() {
        return name;
    }

    /** What a generated game was made from; null on a hand-built one. */
    public GameSeed seed() {
        return seed;
    }

    /** Material name to pattern name, in the order written; never null. */
    public Map<String, String> materialPatterns() {
        return materialPatterns;
    }

    /**
     * The game's own faction relations (docs/creatures.md, "Factions"), in the order written; never null,
     * empty (absent in JSON) when it has none and plays by {@link Factions#standard()}.
     */
    public Map<String, Faction> factions() {
        return factions;
    }

    /** The relations its creatures play by: its own, else the standard ones. */
    public Map<String, Faction> relations() {
        return factions.isEmpty() ? Factions.standard() : factions;
    }

    /** The same game with these faction relations of its own; empty plays by the standard ones. */
    public Game withFactions(Map<String, Faction> newFactions) {
        Game copy = copy();
        copy.factions = Factions.checked(newFactions);
        return copy;
    }

    /** Never null. */
    public GameStatus status() {
        return status;
    }

    /** When the status was set, on an archived game when it was closed; null: since the game was made. */
    public Instant statusAt() {
        return statusAt;
    }

    /** Why a closed or archived game was closed; null on an open or idle one. */
    public ClosedBecause closedBecause() {
        return closedBecause;
    }

    /** How it went, on a game its character's death ended; null on any other. */
    public GameResult result() {
        return result;
    }

    /** The user who made it; null when a seeder or a service did. */
    public Owner owner() {
        return owner;
    }

    /** The same game, owned by {@code newOwner}. */
    public Game withOwner(Owner newOwner) {
        Game copy = copy();
        copy.owner = Check.required(newOwner, "owner");
        copy.validate();
        return copy;
    }

    /** Whether the user {@code sub} owns it. */
    public boolean ownedBy(String sub) {
        return owner != null && owner.sub().equals(sub);
    }

    /** Whether intents are taken in it. */
    public boolean playable() {
        return status.playable();
    }

    /**
     * The game closed at {@code at} because of {@code because}.
     *
     * @throws IllegalStateException if it is already closed or archived
     */
    public Game closed(ClosedBecause because, Instant at) {
        if (!playable()) {
            throw new IllegalStateException(id() + " is already " + status.name().toLowerCase(Locale.ROOT));
        }
        return withStatus(GameStatus.CLOSED, Check.required(because, "closedBecause"), at);
    }

    /**
     * The game closed at {@code at} because its characters have died, the last with {@code howItWent}.
     *
     * @throws IllegalStateException if it is already closed or archived
     */
    public Game died(GameResult howItWent, Instant at) {
        Game copy = closed(ClosedBecause.DIED, at).copy();
        copy.result = Check.required(howItWent, "result");
        copy.validate();
        return copy;
    }

    /**
     * The closed game archived (#505): its areas are being deleted, and it keeps why and when it was closed.
     *
     * @throws IllegalStateException if it isn't closed
     */
    public Game archived() {
        if (status != GameStatus.CLOSED) {
            throw new IllegalStateException(id() + " is " + status.name().toLowerCase(Locale.ROOT) + ", not closed");
        }
        return withStatus(GameStatus.ARCHIVED, closedBecause, statusAt);
    }

    /**
     * What the sweep makes of the game at {@code now}, nobody having acted in it since {@code lastActive}
     * (docs/games.md, "Game status"): idle after {@code idleAfter}, open again once someone acts, closed
     * ({@code idle}) after {@code closeAfter}. Itself when nothing changes.
     */
    public Game swept(Instant lastActive, Instant now, Duration idleAfter, Duration closeAfter) {
        GameStatus next = status.swept(Duration.between(lastActive, now), idleAfter, closeAfter);
        if (next == status) {
            return this;
        }
        return withStatus(next, next == GameStatus.CLOSED ? ClosedBecause.IDLE : null, now);
    }

    private Game withStatus(GameStatus newStatus, ClosedBecause because, Instant at) {
        Game copy = copy();
        copy.status = newStatus;
        copy.closedBecause = because;
        copy.statusAt = Check.required(at, "statusAt");
        copy.validate();
        return copy;
    }

    /** True when the stored map no longer fitted the catalogue and was made again on read. */
    public boolean remade() {
        return remade;
    }

    @Override
    protected void validate() {
        super.validate();
        Check.text(name, "name");
        materialPatterns = materialPatterns == null ? Map.of() : ordered(materialPatterns);
        factions = factions == null ? Map.of() : Factions.checked(factions);
        status = status == null ? GameStatus.OPEN : status;
        checkEnding();
        if (!MaterialPatterns.valid(materialPatterns)) {
            materialPatterns = seed != null ? MaterialPatterns.draw(seed.value()).patterns()
                    : Materials.fallbackPatterns();
            remade = true;
        }
    }

    /** Why it was closed is said when it is, and how it went only when a death closed it. */
    private void checkEnding() {
        if (status.playable() != (closedBecause == null)) {
            throw new IllegalArgumentException("closedBecause: " + (closedBecause == null
                    ? "required on a " + status.name().toLowerCase(Locale.ROOT) + " game"
                    : "only on a closed or archived game"));
        }
        if (result != null && closedBecause != ClosedBecause.DIED) {
            throw new IllegalArgumentException("result: only on a game that a death ended");
        }
    }

    private static Map<String, String> checked(Map<String, String> patterns) {
        Check.required(patterns, "materialPatterns").forEach((material, pattern) -> {
            String problem = MaterialPatterns.problem(material, pattern);
            if (problem != null) {
                throw new IllegalArgumentException("materialPatterns: " + problem);
            }
        });
        return patterns;
    }

    private static Map<String, String> ordered(Map<String, String> patterns) {
        return Collections.unmodifiableMap(new LinkedHashMap<>(patterns));
    }
}
