package com.pessimisticit.scarcity.codex.character;

import com.pessimisticit.scarcity.world.model.character.CharacterClass;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * The fighter: apt at toughness (1.2), armour and shields (1.1), less so at throwing and unarmed (0.9), and at the
 * baseline 1.0 elsewhere, 1.0 being the aptitude the combat simulation tunes the character at (#1518).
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
    public Map<String, Double> aptitudes() {
        return APTITUDES;
    }

    private static Map<String, Double> fighterAptitudes() {
        Map<String, Double> aptitudes = new LinkedHashMap<>();
        aptitudes.put("toughness", 1.2);
        aptitudes.put("armour", 1.1);
        aptitudes.put("shields", 1.1);
        aptitudes.put("swords", 1.0);
        aptitudes.put("axes", 1.0);
        aptitudes.put("maces", 1.0);
        aptitudes.put("hammers", 1.0);
        aptitudes.put("clubs", 1.0);
        aptitudes.put("flails", 1.0);
        aptitudes.put("spears", 1.0);
        aptitudes.put("polearms", 1.0);
        aptitudes.put("dodging", 1.0);
        aptitudes.put("throwing", 0.9);
        aptitudes.put("unarmed", 0.9);
        return Collections.unmodifiableMap(aptitudes);
    }
}
