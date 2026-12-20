package com.pessimisticit.scarcity.codex.character;

import com.pessimisticit.scarcity.world.model.character.CharacterClass;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * The fighter: grows tough (2 hp a level) and is apt at armour, shields and the heavier weapons, less so at dodging
 * and throwing. Its values are first cuts until the combat simulation tunes them (#1518).
 */
public final class Fighter implements CharacterClass {

    /** Its name. */
    public static final String NAME = "fighter";

    private static final Map<String, Double> APTITUDES = fighterAptitudes();

    @Override
    public String name() {
        return NAME;
    }

    @Override
    public double hpPerLevel() {
        return 2.0;
    }

    @Override
    public Map<String, Double> aptitudes() {
        return APTITUDES;
    }

    private static Map<String, Double> fighterAptitudes() {
        Map<String, Double> aptitudes = new LinkedHashMap<>();
        aptitudes.put("armour", 1.4);
        aptitudes.put("shields", 1.4);
        aptitudes.put("swords", 1.3);
        aptitudes.put("axes", 1.3);
        aptitudes.put("maces", 1.3);
        aptitudes.put("hammers", 1.2);
        aptitudes.put("clubs", 1.2);
        aptitudes.put("flails", 1.2);
        aptitudes.put("spears", 1.2);
        aptitudes.put("polearms", 1.2);
        aptitudes.put("dodging", 0.9);
        aptitudes.put("throwing", 0.9);
        return Collections.unmodifiableMap(aptitudes);
    }
}
