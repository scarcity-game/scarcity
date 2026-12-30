package com.pessimisticit.scarcity.world.model.rules;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.pessimisticit.scarcity.world.model.Check;
import com.pessimisticit.scarcity.world.model.Content;
import com.pessimisticit.scarcity.world.model.Creature;
import com.pessimisticit.scarcity.world.model.Draws;
import com.pessimisticit.scarcity.world.model.Item;
import com.pessimisticit.scarcity.world.model.ItemTemplate;
import com.pessimisticit.scarcity.world.model.Slot;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.random.RandomGenerator;

/**
 * One piece of the gear a creature of a prototype may be made with (docs/action-types.md, "Kits"): with
 * chance {@code p}, {@code count} of {@code item}, 1 when absent. The standard kits are {@code /kits.json}, a list
 * per prototype; a prototype it doesn't list is made with nothing.
 */
public record Kit(@JsonProperty(required = true) ItemTemplate item, @JsonProperty(required = true) double p,
        Integer count) {

    public Kit {
        Check.of("item").required(item);
        Check.of("p").probability(p);
        count = count == null ? 1 : count;
        if (count < 1) {
            throw new IllegalArgumentException("count: at least 1, got " + count);
        }
    }

    /** One {@code item} with {@code chance}. */
    public Kit(ItemTemplate item, double chance) {
        this(item, chance, null);
    }

    /** The same piece, but of {@code newItem}. */
    Kit of(ItemTemplate newItem) {
        return new Kit(newItem, p, count);
    }

    /** The file's shape: {@code {"kits": {prototype: [{"item": {"prototype": name}, "p", "count"}, ...]}}}. */
    record File(@JsonProperty(required = true) Map<String, List<Kit>> kits) {
        File {
            Map<String, List<Kit>> copy = new LinkedHashMap<>();
            kits.forEach((prototype, pieces) -> copy.put(prototype, List.copyOf(pieces)));
            kits = Collections.unmodifiableMap(copy);
        }
    }

    /** The kit of {@code prototype}, in the file's order; empty when it has none. */
    public static List<Kit> of(String prototype) {
        return Standard.KITS.getOrDefault(prototype, List.of());
    }

    /** Every prototype's kit, in the file's order. */
    public static Map<String, List<Kit>> standard() {
        return Standard.KITS;
    }

    /**
     * The items {@code creature} is made with: for each piece of its prototype's kit in order, a bernoulli of
     * {@code p}, and for one it gets, each of it made ({@link ItemTemplate#make}: its mass, then a weapon's damage,
     * accuracy, reach, strike time and chance to crit, or an armour's protection). None of these draws is
     * logged. A piece is equipped when the creature has all its slots and no earlier piece took one, else carried.
     */
    public static List<Item> draw(RandomGenerator rng, Creature creature) {
        return draw(rng, creature, of(creature.prototype()));
    }

    /**
     * The items {@code creature} is made with from {@code kits}, drawn as {@link #draw(RandomGenerator, Creature)}
     * draws its prototype's.
     */
    public static List<Item> draw(RandomGenerator rng, Creature creature, List<Kit> kits) {
        List<Item> items = new ArrayList<>();
        Set<Slot> taken = EnumSet.noneOf(Slot.class);
        Draws draws = new Draws(rng);
        for (Kit kit : kits) {
            if (!draws.bernoulli(kit.p()).value()) {
                continue;
            }
            Item item = kit.item().make(rng, kit.count());
            boolean free = item.slots().stream().noneMatch(taken::contains);
            if (!item.slots().isEmpty() && free && creature.fits(item.slots())) {
                taken.addAll(item.slots());
                item = item.withEquipped(true);
            }
            items.add(item);
        }
        return items;
    }

    /** The content's kits, read on first use. */
    private static final class Standard {
        private static final Map<String, List<Kit>> KITS = Content.get().read("/kits.json", File.class).kits();
    }
}
