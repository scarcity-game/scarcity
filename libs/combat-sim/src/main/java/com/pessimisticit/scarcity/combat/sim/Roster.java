package com.pessimisticit.scarcity.combat.sim;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.pessimisticit.scarcity.world.model.Check;
import com.pessimisticit.scarcity.world.model.ItemPrototypes;
import com.pessimisticit.scarcity.world.model.WorldJson;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Who fights whom ({@code /combat-sim/roster.json}): the creatures, the fighter at each of its levels with each
 * loadout, and the win rates the fighter should have with the target loadout.
 *
 * @param fighterSkills the skills the fighter has discovered at each fighter level ({@link #levelKey}): an
 *     illustrative spend of its skill points, the weapon skills given for every loadout alike
 * @param loadouts item prototypes the fighter wears, by loadout name
 * @param targets P(fighter wins) with {@code targetLoadout}, by fighter level ({@link #levelKey}) then creature
 */
public record Roster(
        @JsonProperty(required = true) Map<String, Archetype> creatures,
        @JsonProperty(required = true) Archetype fighter,
        @JsonProperty(required = true) List<Double> fighterLevels,
        @JsonProperty(required = true) Map<String, Map<String, Double>> fighterSkills,
        @JsonProperty(required = true) Map<String, List<String>> loadouts,
        @JsonProperty(required = true) String targetLoadout,
        @JsonProperty(required = true) Map<String, Map<String, Double>> targets) {

    public Roster {
        creatures = Collections.unmodifiableMap(new LinkedHashMap<>(creatures));
        fighterLevels = List.copyOf(fighterLevels);
        fighterSkills = checkedSkills(fighterSkills, fighterLevels);
        Map<String, List<String>> kits = new LinkedHashMap<>();
        loadouts.forEach((loadout, items) -> {
            items.forEach(ItemPrototypes::get);
            kits.put(loadout, List.copyOf(items));
        });
        loadouts = Collections.unmodifiableMap(kits);
        if (!loadouts.containsKey(targetLoadout)) {
            throw new IllegalArgumentException("targetLoadout: no loadout " + targetLoadout);
        }
        targets = checkedTargets(targets, creatures);
    }

    private static Map<String, Map<String, Double>> checkedSkills(Map<String, Map<String, Double>> skills,
            List<Double> levels) {
        Map<String, Map<String, Double>> byLevel = new LinkedHashMap<>();
        for (double level : levels) {
            Map<String, Double> row = skills.get(levelKey(level));
            if (row == null) {
                throw new IllegalArgumentException("fighterSkills: no skills for level " + levelKey(level));
            }
            row.forEach((skill, value) -> Check.nonNegative(value, "fighterSkills." + skill));
            byLevel.put(levelKey(level), Collections.unmodifiableMap(new LinkedHashMap<>(row)));
        }
        return Collections.unmodifiableMap(byLevel);
    }

    private static Map<String, Map<String, Double>> checkedTargets(Map<String, Map<String, Double>> targets,
            Map<String, Archetype> creatures) {
        Map<String, Map<String, Double>> byLevel = new LinkedHashMap<>();
        targets.forEach((level, row) -> {
            row.forEach((creature, probability) -> {
                Check.probability(probability, "targets." + level + "." + creature);
                if (!creatures.containsKey(creature)) {
                    throw new IllegalArgumentException("targets." + level + ": no creature " + creature);
                }
            });
            byLevel.put(level, Collections.unmodifiableMap(new LinkedHashMap<>(row)));
        });
        return Collections.unmodifiableMap(byLevel);
    }

    /** The roster the committed report is made from. */
    public static Roster standard() {
        return WorldJson.fromResource("/combat-sim/roster.json", Roster.class);
    }

    /** A level as the targets name it: {@code 1}, {@code 2.5}. */
    static String levelKey(double level) {
        return level == Math.rint(level) ? Long.toString((long) level) : Double.toString(level);
    }

    /**
     * Every fight to run: the fighter at each level with each loadout against each creature (with its target, if
     * any), then each creature against each.
     */
    List<Matchup> matchups() {
        List<Matchup> matchups = new ArrayList<>();
        for (double level : fighterLevels) {
            Archetype atLevel = fighter.atLevel(level).withSkills(fighterSkills.get(levelKey(level)));
            Map<String, Double> row = targets.getOrDefault(levelKey(level), Map.of());
            loadouts.forEach((loadout, items) -> creatures.forEach((key, creature) -> matchups.add(new Matchup(
                    Matchup.Kind.FIGHTER, "level " + levelKey(level), loadout, key, atLevel, items, creature,
                    loadout.equals(targetLoadout) ? row.get(key) : null))));
        }
        creatures.forEach((rowKey, left) -> creatures.forEach((key, right) -> matchups.add(new Matchup(
                Matchup.Kind.CREATURE, rowKey, null, key, left, List.of(), right, null))));
        return matchups;
    }
}
