package com.pessimisticit.scarcity.codex.character;

import com.pessimisticit.scarcity.codex.item.PotionOfHealing;
import com.pessimisticit.scarcity.world.model.ItemTemplate;
import com.pessimisticit.scarcity.world.model.character.Background;
import com.pessimisticit.scarcity.world.model.rules.Kit;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The adventurer: sets out knowing the sword (3.0) and a little of armour, shields and dodging (1.0), with a short
 * sword, a buckler, leather armour, a leather cap, leather boots and a potion of healing.
 */
public final class Adventurer implements Background {

    /** Its name. */
    public static final String NAME = "adventurer";

    private static final Map<String, Double> SKILLS = adventurerSkills();

    private static final List<Kit> KIT = List.of(
            new Kit(new ItemTemplate("short-sword"), 1.0),
            new Kit(new ItemTemplate("buckler"), 1.0),
            new Kit(new ItemTemplate("leather-armour"), 1.0),
            new Kit(new ItemTemplate("leather-cap"), 1.0),
            new Kit(new ItemTemplate("leather-boots"), 1.0),
            new Kit(new ItemTemplate(PotionOfHealing.PROTOTYPE), 1.0));

    @Override
    public String name() {
        return NAME;
    }

    @Override
    public Map<String, Double> skills() {
        return SKILLS;
    }

    @Override
    public List<Kit> kit() {
        return KIT;
    }

    private static Map<String, Double> adventurerSkills() {
        Map<String, Double> skills = new LinkedHashMap<>();
        skills.put("swords", 3.0);
        skills.put("armour", 1.0);
        skills.put("shields", 1.0);
        skills.put("dodging", 1.0);
        return Collections.unmodifiableMap(skills);
    }
}
