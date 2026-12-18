package com.pessimisticit.scarcity.world.model;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * The faction relations (docs/resources.md, "Factions"): faction name to its {@link Faction}. The
 * standard map is {@code /factions.json}; a game may set its own ({@link Game#factions()}). A
 * faction a map doesn't list is neutral.
 */
public final class Factions {

    /** The side of every player entity, whatever its faction. */
    public static final String PLAYER = "player";

    private Factions() {
    }

    /** The file's shape: {@code {"factions": {name: {"hostileTo": [...]}}}}. */
    record File(@JsonProperty(required = true) Map<String, Faction> factions) {
    }

    /** The standard relations, in the file's order. */
    public static Map<String, Faction> standard() {
        return Standard.RELATIONS;
    }

    /** The side {@code entity} is on: {@link #PLAYER} for a player, else its faction; null for none. */
    public static String side(Entity entity) {
        return entity instanceof Player ? PLAYER : entity.faction();
    }

    /**
     * Whether {@code self} would attack {@code other} under {@code factions}: {@code other} is one of
     * its foes, or {@code other}'s side is in the {@code hostileTo} of {@code self}'s faction.
     */
    public static boolean hostile(Map<String, Faction> factions, Entity self, Entity other) {
        return hostile(factions, self, other.id(), side(other));
    }

    /** {@link #hostile(Map, Entity, Entity)} for another that is no longer there: its id and its {@link #side}. */
    public static boolean hostile(Map<String, Faction> factions, Entity self, String otherId, String otherSide) {
        if (self.foes().contains(otherId)) {
            return true;
        }
        Faction own = self.faction() == null ? null : factions.get(self.faction());
        return otherSide != null && own != null && own.hostileTo().contains(otherSide);
    }

    /** {@code factions} checked and in order, unmodifiable. */
    static Map<String, Faction> checked(Map<String, Faction> factions) {
        Map<String, Faction> copy = new LinkedHashMap<>();
        Check.required(factions, "factions").forEach((name, faction) ->
                copy.put(Check.text(name, "factions"), Check.required(faction, "factions." + name)));
        return Collections.unmodifiableMap(copy);
    }

    /** The content's relations, read on first use. */
    private static final class Standard {
        private static final Map<String, Faction> RELATIONS =
                checked(Content.get().read("/factions.json", File.class).factions());

        private Standard() {
        }
    }
}
