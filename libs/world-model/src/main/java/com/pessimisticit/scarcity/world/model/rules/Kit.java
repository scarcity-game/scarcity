package com.pessimisticit.scarcity.world.model.rules;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.pessimisticit.scarcity.world.model.Check;
import com.pessimisticit.scarcity.world.model.Creature;
import com.pessimisticit.scarcity.world.model.Draws;
import com.pessimisticit.scarcity.world.model.Item;
import com.pessimisticit.scarcity.world.model.ItemPrototypes;
import com.pessimisticit.scarcity.world.model.ItemTemplate;
import com.pessimisticit.scarcity.world.model.Slot;
import com.pessimisticit.scarcity.world.model.WorldJson;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.random.RandomGenerator;

/**
 * One piece of the gear a creature of a prototype may be made with (docs/action-types.md, {@code spawn-make}): with
 * chance {@code p}, one {@code item}. The standard kits are {@code /kits.json}, a list per prototype; a prototype it
 * doesn't list is made with nothing.
 */
public record Kit(@JsonProperty(required = true) ItemTemplate item, @JsonProperty(required = true) double p) {

    private static final Map<String, List<Kit>> STANDARD = load();

    public Kit {
        Check.required(item, "item");
        Check.probability(p, "p");
    }

    /** The file's shape: {@code {"kits": {prototype: [{"item": {"prototype": name}, "p"}, ...]}}}. */
    record File(@JsonProperty(required = true) Map<String, List<Kit>> kits) {
    }

    /** The kit of {@code prototype}, in the file's order; empty when it has none. */
    public static List<Kit> of(String prototype) {
        return STANDARD.getOrDefault(prototype, List.of());
    }

    /** Every prototype's kit, in the file's order. */
    public static Map<String, List<Kit>> standard() {
        return STANDARD;
    }

    /**
     * The items {@code creature} is made with: for each piece of its prototype's kit in order, a bernoulli of
     * {@code p}, and for one it gets, its mass ({@link Draws#vary} of the prototype's), then a weapon's damage, accuracy, reach and strike time and
     * an armour's protection ({@link Item#varied}). None of these draws is
     * logged. A piece is equipped when the creature has all its slots and no earlier piece took one, else carried.
     */
    public static List<Item> draw(RandomGenerator rng, Creature creature) {
        List<Item> items = new ArrayList<>();
        Set<Slot> taken = EnumSet.noneOf(Slot.class);
        for (Kit kit : of(creature.prototype())) {
            if (!Draws.bernoulli(rng, kit.p()).value()) {
                continue;
            }
            double mass = ItemPrototypes.get(kit.item().prototype()).mass();
            Item item = kit.item().of(Draws.vary(rng, mass, Draws.VARIATION).value()).varied(rng);
            boolean free = item.slots().stream().noneMatch(taken::contains);
            if (!item.slots().isEmpty() && free && creature.fits(item.slots())) {
                taken.addAll(item.slots());
                item = item.withEquipped(true);
            }
            items.add(item);
        }
        return items;
    }

    private static Map<String, List<Kit>> load() {
        Map<String, List<Kit>> copy = new LinkedHashMap<>();
        WorldJson.fromResource("/kits.json", File.class).kits()
                .forEach((prototype, kits) -> copy.put(prototype, List.copyOf(kits)));
        return Collections.unmodifiableMap(copy);
    }
}
