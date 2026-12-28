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
import java.util.Optional;
import java.util.Set;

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
 */
public record Roster(
        @JsonProperty(required = true) List<String> creatures,
        @JsonProperty(required = true) CharacterChoice character,
        @JsonProperty(required = true) List<Double> fighterLevels,
        @JsonProperty(required = true) Map<String, Loadout> loadouts,
        @JsonProperty(required = true) Map<String, Target> targets) {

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
     * The character at any whole {@code level}: with the loadout of the last level it is judged at, and the points that
     * loadout has spent on the way to the next, skill by skill; past the last, spent on in the same proportions.
     */
    FighterBuild fighterAt(int level) {
        double judged = fighterLevels.stream().filter(each -> each <= level).max(Double::compare).orElseThrow();
        String name = targets.get(levelKey(judged)).loadout();
        Loadout loadout = loadouts.get(name);
        return new FighterBuild(character, level, name, loadout.items(), points(loadout, judged, level));
    }

    private Map<String, Integer> points(Loadout loadout, double judged, int level) {
        Map<String, Integer> from = loadout.pointsAt(levelKey(judged));
        Optional<Double> next = fighterLevels.stream().filter(each -> each > judged).min(Double::compare);
        Map<String, Integer> points = new LinkedHashMap<>();
        Map<String, Integer> toward = next.map(each -> loadout.pointsAt(levelKey(each))).orElse(from);
        toward.forEach((skill, then) -> {
            int now = from.getOrDefault(skill, 0);
            double spent = next.map(each -> now + (level - judged) / (each - judged) * (then - now))
                    .orElseGet(() -> now * (level - 1) / (judged - 1));
            if (spent >= 1) {
                points.put(skill, (int) Math.floor(spent));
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
