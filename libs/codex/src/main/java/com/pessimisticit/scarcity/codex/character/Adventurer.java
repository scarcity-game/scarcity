package com.pessimisticit.scarcity.codex.character;

import com.pessimisticit.scarcity.world.model.ItemTemplate;
import com.pessimisticit.scarcity.world.model.character.Background;
import com.pessimisticit.scarcity.world.model.rules.Kit;
import java.util.List;

/** The adventurer: sets out with a short sword, a buckler, leather armour, a leather cap and leather boots. */
public final class Adventurer implements Background {

    /** Its name. */
    public static final String NAME = "adventurer";

    private static final List<Kit> KIT = List.of(
            new Kit(new ItemTemplate("short-sword"), 1.0),
            new Kit(new ItemTemplate("buckler"), 1.0),
            new Kit(new ItemTemplate("leather-armour"), 1.0),
            new Kit(new ItemTemplate("leather-cap"), 1.0),
            new Kit(new ItemTemplate("leather-boots"), 1.0));

    @Override
    public String name() {
        return NAME;
    }

    @Override
    public List<Kit> kit() {
        return KIT;
    }
}
