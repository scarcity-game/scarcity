package com.pessimisticit.scarcity.world.model;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonValue;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * The faction relations (docs/creatures.md, "Factions"): faction name to its {@link Faction}, in the
 * order written; in JSON, that object. Every game plays by the standard ones, {@code /factions.json}. A faction they
 * don't list is neutral.
 */
public record Factions(@JsonValue Map<String, Faction> byName) {

    /** The side of every player entity, whatever its faction. */
    public static final String PLAYER = "player";

    /** No relations: every faction is neutral. */
    public static final Factions NONE = new Factions(Map.of());

    /** Copies {@code byName}, unchecked: whoever holds relations calls {@link #checked()}. */
    @JsonCreator(mode = JsonCreator.Mode.DELEGATING)
    public Factions {
        byName = Collections.unmodifiableMap(new LinkedHashMap<>(Check.of("factions").required(byName)));
    }

    /** The file's shape: {@code {"factions": {name: {"hostileTo": [...]}}}}. */
    record File(@JsonProperty(required = true) Factions factions) {
    }

    /** The standard relations, in the file's order. */
    public static Factions standard() {
        return Standard.RELATIONS;
    }

    /**
     * Whether {@code self} would attack {@code other}: {@code other} is one of its foes, or
     * {@code other}'s {@link Entity#side() side} is in the {@code hostileTo} of {@code self}'s faction.
     */
    public boolean hostile(Entity self, Entity other) {
        return hostile(self, other.id(), other.side());
    }

    /** {@link #hostile(Entity, Entity)} for another that is gone: its id and its {@link Entity#side() side}. */
    public boolean hostile(Entity self, String otherId, String otherSide) {
        if (self.foes().contains(otherId)) {
            return true;
        }
        Faction own = self.faction() == null ? null : byName.get(self.faction());
        return otherSide != null && own != null && own.hostileTo().contains(otherSide);
    }

    /** Whether those of {@code faction} attack players on sight. */
    public boolean attacksPlayers(String faction) {
        Faction relations = faction == null ? null : byName.get(faction);
        return relations != null && relations.hostileTo().contains(PLAYER);
    }

    /** Whether none is listed, which also leaves the key out of JSON. */
    public boolean isEmpty() {
        return byName.isEmpty();
    }

    /**
     * These relations.
     *
     * @throws IllegalArgumentException naming {@code factions} on a blank name or a missing faction
     */
    Factions checked() {
        byName.forEach((name, faction) -> {
            Check.of("factions").text(name);
            Check.of("factions." + name).required(faction);
        });
        return this;
    }

    /** The content's relations, read on first use. */
    private static final class Standard {
        private static final Factions RELATIONS =
                Content.get().read("/factions.json", File.class).factions().checked();

        private Standard() {
        }
    }
}
