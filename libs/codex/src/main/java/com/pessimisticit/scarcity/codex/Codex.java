package com.pessimisticit.scarcity.codex;

import com.pessimisticit.scarcity.codex.item.ItemList;
import com.pessimisticit.scarcity.codex.mob.SpeciesList;
import com.pessimisticit.scarcity.world.model.Content;
import com.pessimisticit.scarcity.world.model.Item;
import com.pessimisticit.scarcity.world.model.mob.Species;
import java.util.List;

/**
 * The game's content, found by the model through {@link java.util.ServiceLoader} ({@link Content}): every species
 * ({@link SpeciesList}) and item class ({@link ItemList}), and the data files in this module's resources
 * ({@code kits.json}, {@code factions.json}, {@code appearances.json}).
 */
public final class Codex implements Content {

    @Override
    public List<Species> species() {
        return SpeciesList.all();
    }

    @Override
    public List<Item> items() {
        return ItemList.all();
    }
}
