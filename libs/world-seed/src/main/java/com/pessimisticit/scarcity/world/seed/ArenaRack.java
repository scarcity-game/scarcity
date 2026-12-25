package com.pessimisticit.scarcity.world.seed;

import com.pessimisticit.scarcity.world.model.Ids;
import com.pessimisticit.scarcity.world.model.Item;
import com.pessimisticit.scarcity.world.model.ItemTemplate;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.ResourceKind;
import java.util.ArrayList;
import java.util.List;
import java.util.random.RandomGenerator;

/** The arena's rack (docs/games.md, "New games"): a stash of sample gear beside the player, to pick up and try on. */
public final class ArenaRack {

    /** One of each of these item prototypes. */
    public static final List<String> ITEMS = List.of("short-sword", "buckler", "leather-cap", "leather-armour",
            "cloak", "leather-boots", "copper-ring", "copper-bracelet", "amulet");

    /** Where it lies: this far east of the middle, where the player stands. */
    public static final Position SPOT = new Position(ArenaGame.MIDDLE.x() + 1.5, ArenaGame.MIDDLE.y());

    private ArenaRack() {
    }

    /**
     * The rack at {@link #SPOT}: each item made from {@code rng} ({@link ItemTemplate#make}), then its id, in
     * {@link #ITEMS} order, and last the stash's id.
     */
    static FilledStash make(RandomGenerator rng) {
        List<Item> items = new ArrayList<>();
        for (String prototype : ITEMS) {
            items.add(new ItemTemplate(prototype).make(rng).withId(Ids.newId(ResourceKind.ITEM, rng)));
        }
        return FilledStash.at(SPOT, items).withId(Ids.newId(ResourceKind.ENTITY, rng));
    }
}
