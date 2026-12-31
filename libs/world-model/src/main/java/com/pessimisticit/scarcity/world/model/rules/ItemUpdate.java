package com.pessimisticit.scarcity.world.model.rules;

import com.pessimisticit.scarcity.world.model.Item;

/** Where an item's new state is written: the area ({@link EffectContext#updateItem}), or a copy ({@link Refit}). */
@FunctionalInterface
interface ItemUpdate {

    void updateItem(String id, Item state);
}
