package com.pessimisticit.scarcity.world.play;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Item;
import com.pessimisticit.scarcity.world.model.Stash;
import com.pessimisticit.scarcity.world.model.item.Armour;
import com.pessimisticit.scarcity.world.model.item.Jewellery;
import com.pessimisticit.scarcity.world.model.item.Potion;
import com.pessimisticit.scarcity.world.model.item.Shield;
import com.pessimisticit.scarcity.world.model.item.Weapon;
import com.pessimisticit.scarcity.world.model.rules.PickUp;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

/**
 * What a walk picks up on its way (docs/actions.md, "Going somewhere"): what is of one of its {@code kinds}, and what
 * nobody put down on purpose.
 */
record Loot(Set<Kind> kinds) {

    /** A kind of item, as the player says which they want. */
    enum Kind {
        /** Made to be thrown, a weapon too: a dart, a dagger. */
        @JsonProperty("throwable") THROWABLE,
        @JsonProperty("potion") POTION,
        @JsonProperty("jewellery") JEWELLERY,
        /** One that isn't made to be thrown. */
        @JsonProperty("weapon") WEAPON,
        /** Shields too. */
        @JsonProperty("armour") ARMOUR,
        @JsonProperty("other") OTHER;

        /** As a request's query says it: {@code potion}. */
        static Kind named(String name) {
            return valueOf(name.toUpperCase(Locale.ROOT));
        }

        static Kind of(Item item) {
            if (item.throwable()) {
                return THROWABLE;
            }
            return switch (item) {
                case Potion _ -> POTION;
                case Jewellery _ -> JEWELLERY;
                case Weapon _ -> WEAPON;
                case Armour _, Shield _ -> ARMOUR;
                default -> OTHER;
            };
        }
    }

    Loot {
        kinds = Set.copyOf(kinds);
    }

    /** The stashes {@code walker} knows of with any of it, nearest first as the crow flies. */
    List<Entity> stashes(Walker walker) {
        return walker.shown().entities().values().stream().filter(Stash.class::isInstance)
                .filter(stash -> in(walker, stash).isPresent())
                .sorted(Comparator.comparingDouble(stash -> stash.position().distanceTo(walker.position()))).toList();
    }

    /** One of it that {@code walker} can pick up from where it stands. */
    Optional<Item> inReach(Walker walker) {
        return kinds.isEmpty() ? Optional.empty() : stashes(walker).stream().filter(stash -> !stash.remembered())
                .filter(stash -> stash.position().distanceTo(walker.position()) <= PickUp.REACH)
                .findFirst().flatMap(stash -> in(walker, stash));
    }

    private Optional<Item> in(Walker walker, Entity stash) {
        return walker.shown().itemsIn(stash.id()).stream().map(walker.shown()::peekItem)
                .filter(item -> !item.putDown() && kinds.contains(Kind.of(item))).findFirst();
    }
}
