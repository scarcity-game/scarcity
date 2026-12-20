package com.pessimisticit.scarcity.codex.character;

import com.pessimisticit.scarcity.world.model.character.CharacterClass;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The fighter: grows tough (2 hp a level) and starts knowing swords, armour and shields, with points to spend on them.
 * Its values are first cuts until the combat simulation tunes them (#1518).
 */
public final class Fighter implements CharacterClass {

    /** Its name. */
    public static final String NAME = "fighter";

    private static final Map<String, Double> SKILLS = startingSkills();

    private static final List<String> ACTIONS =
            List.of("step", "wait", "strike", "pick-up", "drop", "equip", "unequip", "train");

    @Override
    public String name() {
        return NAME;
    }

    @Override
    public double hpPerLevel() {
        return 2.0;
    }

    @Override
    public Map<String, Double> skills() {
        return SKILLS;
    }

    @Override
    public int skillPoints() {
        return 3;
    }

    @Override
    public List<String> actions() {
        return ACTIONS;
    }

    private static Map<String, Double> startingSkills() {
        Map<String, Double> skills = new LinkedHashMap<>();
        skills.put("swords", 1.0);
        skills.put("armour", 0.0);
        skills.put("shields", 0.0);
        return Collections.unmodifiableMap(skills);
    }
}
