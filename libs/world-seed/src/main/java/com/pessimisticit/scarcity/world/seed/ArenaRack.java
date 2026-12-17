package com.pessimisticit.scarcity.world.seed;

import com.pessimisticit.scarcity.world.model.Draws;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Ids;
import com.pessimisticit.scarcity.world.model.Item;
import com.pessimisticit.scarcity.world.model.ItemPrototypes;
import com.pessimisticit.scarcity.world.model.ItemTemplate;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.ResourceKind;
import com.pessimisticit.scarcity.world.model.Stash;
import java.util.ArrayList;
import java.util.List;
import java.util.random.RandomGenerator;

/**
 * The arena's rack (docs/resources.md, "New games"): a stash of sample gear beside the spectator, to pick up and
 * try on. Its {@code stash} has the mass and radius of its {@code items}; each has its id.
 */
public record ArenaRack(Entity stash, List<Item> items) {

    /** One of each of these item prototypes. */
    public static final List<String> ITEMS = List.of("short-sword", "buckler", "leather-cap", "leather-armour",
            "cloak", "leather-boots", "copper-ring", "copper-bracelet", "amulet");

    /** Where it lies: this far east of the middle, where the spectator stands. */
    public static final Position SPOT = new Position(ArenaGame.MIDDLE.x() + 1.5, ArenaGame.MIDDLE.y());

    public ArenaRack {
        items = List.copyOf(items);
    }

    /**
     * The rack at {@link #SPOT}: each item's mass drawn from {@code rng} about its prototype's ({@code Draws.vary}),
     * then its weapon's values ({@link Item#varied}) and its id, in {@link #ITEMS} order, and last the stash's id.
     */
    static ArenaRack make(RandomGenerator rng) {
        List<Item> items = new ArrayList<>();
        for (String prototype : ITEMS) {
            double mass = Draws.vary(rng, ItemPrototypes.get(prototype).mass(), Draws.VARIATION).value();
            items.add(new ItemTemplate(prototype).of(mass).varied(rng).withId(Ids.newId(ResourceKind.ITEM, rng)));
        }
        double total = items.stream().mapToDouble(Item::mass).sum();
        Entity stash = Stash.at(SPOT).withMass(total).withRadius(Stash.radiusFor(total));
        return new ArenaRack(stash.withId(Ids.newId(ResourceKind.ENTITY, rng)), items);
    }
}
