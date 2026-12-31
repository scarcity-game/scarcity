package com.pessimisticit.scarcity.world.model.rules;

import com.pessimisticit.scarcity.world.model.Creature;
import com.pessimisticit.scarcity.world.model.Equipment;
import com.pessimisticit.scarcity.world.model.Item;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * What {@code owner} would be with one of its items on or off: the {@code equip} or {@code unequip} effect on a copy of
 * its items, then its derived state refreshed, all in memory. Whether it may is the action's to say.
 */
public record Refit(AreaView areaView, Creature owner) {

    /**
     * @param areaView the area with it done, in which only the owner holds items
     * @param unequipped the ids of the items that came off
     */
    public record Refitted(AreaView areaView, List<String> unequipped) {
    }

    public Refitted equipped(String item) {
        Map<String, Item> held = held();
        Equip.Result result = Equip.INSTANCE.wear(item, owner.id(), areaView, held::put);
        return refreshed(held, result.unequipped());
    }

    public Refitted unequipped(String item) {
        Map<String, Item> held = held();
        Unequip.INSTANCE.takeOff(item, areaView, held::put);
        return refreshed(held, List.of(item));
    }

    /** Its items by id, in the order it holds them. */
    private Map<String, Item> held() {
        Map<String, Item> held = new LinkedHashMap<>();
        areaView.itemsIn(owner.id()).forEach(id -> held.put(id, areaView.peekItem(id)));
        return held;
    }

    private Refitted refreshed(Map<String, Item> held, List<String> unequipped) {
        List<Item> items = List.copyOf(held.values());
        Creature refreshed = new Equipment(owner, items).refreshed(areaView.time());
        return new Refitted(areaView.holding(refreshed, items), unequipped);
    }
}
