package com.pessimisticit.scarcity.combat.sim;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.pessimisticit.scarcity.world.model.Progression;
import com.pessimisticit.scarcity.world.model.WorldJson;
import com.pessimisticit.scarcity.world.model.character.CharacterChoice;
import com.pessimisticit.scarcity.world.model.character.Characters;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.SortedMap;
import java.util.TreeMap;

/**
 * Who fights whom ({@code /combat-sim/roster.json}): the creatures (species of the game, as it spawns them), the
 * character (the game's, of a race, class and background) at each of its levels with each loadout, and the win rates
 * it should have.
 *
 * @param creatures species names ({@code mob} prototypes), in the order the report lists them: by level, so the
 *     matrices read by tier
 * @param character what the fighting character is made of, as a user chooses it
 * @param fighterLevels the levels the fighter is run at
 * @param loadouts what the fighter carries and trains, by loadout name
 * @param targets what to aim for, by fighter level ({@link #levelKey}): the loadout it is judged with then, and
 *     P(fighter wins) against every creature
 * @param milestones what the fighter carries, and the points it has spent, from each of these levels on: only for
 *     {@link #fighterAt}, so mobs of every level are measured; the matrices leave them out
 */
public record Roster(
        @JsonProperty(required = true) List<String> creatures,
        @JsonProperty(required = true) CharacterChoice character,
        @JsonProperty(required = true) List<Double> fighterLevels,
        @JsonProperty(required = true) Map<String, Loadout> loadouts,
        @JsonProperty(required = true) Map<String, Target> targets,
        @JsonProperty(required = true) Map<String, Loadout> milestones) {

    public Roster {
        creatures = List.copyOf(creatures);
        creatures.forEach(Foe::new);
        if (Set.copyOf(creatures).size() != creatures.size()) {
            throw new IllegalArgumentException("creatures: a species twice");
        }
        List<Double> levels = List.copyOf(fighterLevels);
        fighterLevels = levels;
        loadouts = Collections.unmodifiableMap(new LinkedHashMap<>(loadouts));
        Characters.standard().check(character);
        loadouts.forEach((name, loadout) -> checkedPoints(name, loadout, levels));
        targets = checkedTargets(targets, levels, loadouts, creatures);
        milestones = Collections.unmodifiableMap(new LinkedHashMap<>(milestones));
        milestones.forEach((level, loadout) -> checkedPoints(level, loadout, List.of(Double.valueOf(level))));
    }

    private static void checkedPoints(String name, Loadout loadout, List<Double> levels) {
        loadout.points().forEach((key, row) -> {
            double level = levels.stream().filter(each -> levelKey(each).equals(key)).findFirst().orElseThrow(
                    () -> new IllegalArgumentException("loadouts." + name + ": points for level " + key
                            + ", which is no fighter level"));
            int spent = row.values().stream().mapToInt(Integer::intValue).sum();
            int points = Progression.SKILL_POINTS_PER_LEVEL * (new Progression(level).characterLevel() - 1);
            if (spent > points) {
                throw new IllegalArgumentException("loadouts." + name + ".points." + key + ": spends " + spent
                        + " points of the " + points + " a level " + key + " character has");
            }
        });
    }

    /** What the report calls the character: its race and class, such as {@code human fighter}. */
    String characterName() {
        return character.race() + " " + character.characterClass();
    }

    private static Map<String, Target> checkedTargets(Map<String, Target> targets, List<Double> levels,
            Map<String, Loadout> loadouts, List<String> creatures) {
        Map<String, Target> byLevel = new LinkedHashMap<>();
        for (double level : levels) {
            Target target = targets.get(levelKey(level));
            if (target == null) {
                throw new IllegalArgumentException("targets: none for level " + levelKey(level));
            }
            if (!loadouts.containsKey(target.loadout())) {
                throw new IllegalArgumentException("targets." + levelKey(level) + ": no loadout " + target.loadout());
            }
            if (!target.wins().keySet().equals(Set.copyOf(creatures))) {
                throw new IllegalArgumentException("targets." + levelKey(level) + ": wins for exactly the creatures");
            }
            byLevel.put(levelKey(level), target);
        }
        return Collections.unmodifiableMap(byLevel);
    }

    /** The roster the committed report is made from. */
    public static Roster standard() {
        return WorldJson.MODEL.fromResource("/combat-sim/roster.json", Roster.class);
    }

    /** A level as the targets name it: {@code 1}, {@code 2.5}. */
    static String levelKey(double level) {
        return level == Math.rint(level) ? Long.toString((long) level) : Double.toString(level);
    }

    /**
     * The character at any whole {@code level}: with the gear of the last level it is judged at or milestone it has
     * passed, and the points that gear's loadout has spent on the way to the next of them, skill by skill; past the
     * last, spent on in the same proportions.
     */
    FighterBuild fighterAt(int level) {
        SortedMap<Double, Stage> stages = new TreeMap<>();
        for (double each : fighterLevels) {
            String name = targets.get(levelKey(each)).loadout();
            stages.put(each, new Stage(name, loadouts.get(name)));
        }
        milestones.forEach((each, loadout) -> stages.put(Double.valueOf(each), new Stage("level " + each, loadout)));
        double from = stages.headMap(level + 1.0).lastKey();
        Stage stage = stages.get(from);
        SortedMap<Double, Stage> later = stages.tailMap(level + 1.0);
        Map<String, Integer> now = stage.loadout().pointsAt(levelKey(from));
        Map<String, Integer> points = later.isEmpty() ? spentOn(now, (level - 1) / (from - 1))
                : between(now, later.get(later.firstKey()).loadout().pointsAt(levelKey(later.firstKey())),
                        (level - from) / (later.firstKey() - from));
        return new FighterBuild(character, level, stage.name(), stage.loadout().items(), points);
    }

    /** What the character carries from a level on, and what the report calls it. */
    private record Stage(String name, Loadout loadout) {
    }

    private static Map<String, Integer> spentOn(Map<String, Integer> points, double times) {
        Map<String, Integer> spent = new LinkedHashMap<>();
        points.forEach((skill, now) -> spent.put(skill, (int) Math.floor(now * times)));
        return spent;
    }

    /** The points {@code way} (0 to 1) of the way from {@code now} to {@code then}; never fewer than {@code now}. */
    private static Map<String, Integer> between(Map<String, Integer> now, Map<String, Integer> then, double way) {
        Map<String, Integer> points = new LinkedHashMap<>();
        then.forEach((skill, later) -> {
            int from = now.getOrDefault(skill, 0);
            int spent = (int) Math.floor(from + way * (later - from));
            if (spent > 0) {
                points.put(skill, spent);
            }
        });
        return points;
    }

    /** The creatures as combatants, in the roster's order. */
    List<Foe> foes() {
        return creatures.stream().map(Foe::new).toList();
    }

    /**
     * Every fight to run: the fighter at each level with each loadout against each creature (with its target when the
     * loadout is the one judged at that level), then each creature against each.
     */
    List<Matchup> matchups() {
        List<Matchup> matchups = new ArrayList<>();
        List<Foe> foes = foes();
        for (double level : fighterLevels) {
            String key = levelKey(level);
            Target target = targets.get(key);
            loadouts.forEach((name, loadout) -> {
                FighterBuild build = new FighterBuild(character, level, name, loadout.items(), loadout.pointsAt(key));
                for (Foe foe : foes) {
                    matchups.add(new Matchup(Matchup.Kind.FIGHTER, "level " + key, name, foe.species(), build, foe,
                            name.equals(target.loadout()) ? target.wins().get(foe.species()) : null));
                }
            });
        }
        for (Foe left : foes) {
            for (Foe right : foes) {
                matchups.add(new Matchup(Matchup.Kind.CREATURE, left.species(), null, right.species(), left, right,
                        null));
            }
        }
        return matchups;
    }
}
