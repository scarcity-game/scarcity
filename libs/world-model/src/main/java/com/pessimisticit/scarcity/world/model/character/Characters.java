package com.pessimisticit.scarcity.world.model.character;

import com.pessimisticit.scarcity.world.model.Aptitudes;
import com.pessimisticit.scarcity.world.model.Content;
import com.pessimisticit.scarcity.world.model.Controller;
import com.pessimisticit.scarcity.world.model.Creature;
import com.pessimisticit.scarcity.world.model.Draws;
import com.pessimisticit.scarcity.world.model.Equipment;
import com.pessimisticit.scarcity.world.model.Growth;
import com.pessimisticit.scarcity.world.model.Item;
import com.pessimisticit.scarcity.world.model.Player;
import com.pessimisticit.scarcity.world.model.Position;
import com.pessimisticit.scarcity.world.model.ResourceKind;
import com.pessimisticit.scarcity.world.model.Skills;
import com.pessimisticit.scarcity.world.model.rules.Kit;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.random.RandomGenerator;

/**
 * Character generation (docs/creatures.md, "Characters"): the races, classes and backgrounds a character may be made
 * with, by name, and the making. An instance, so a caller says it depends on them and a test can give its own;
 * {@link #standard()} is the game's {@link Content}'s.
 */
public final class Characters {

    /** What every character can do, whatever its race, class or background, before what its items offer. */
    public static final List<String> ACTIONS =
            List.of("step", "rest", "wait", "strike", "throw", "pick-up", "drop", "equip", "unequip", "train",
                    "traverse", "yell");

    private final Map<String, Race> races;
    private final Map<String, CharacterClass> characterClasses;
    private final Map<String, Background> backgrounds;

    /**
     * @throws IllegalArgumentException if a list is empty or names one twice
     */
    public Characters(List<Race> races, List<CharacterClass> characterClasses, List<Background> backgrounds) {
        this.races = byName(races, Race::name, "race");
        this.characterClasses = byName(characterClasses, CharacterClass::name, "characterClass");
        this.backgrounds = byName(backgrounds, Background::name, "background");
    }

    /** The game's: its content's races, classes and backgrounds. */
    public static Characters standard() {
        Content content = Content.get();
        return new Characters(content.races(), content.characterClasses(), content.backgrounds());
    }

    /** The race names, in the content's order. */
    public List<String> races() {
        return List.copyOf(races.keySet());
    }

    /** The class names, in the content's order. */
    public List<String> characterClasses() {
        return List.copyOf(characterClasses.keySet());
    }

    /** The background names, in the content's order. */
    public List<String> backgrounds() {
        return List.copyOf(backgrounds.keySet());
    }

    /** The first race, class and background: what a user gets who picks none. */
    public CharacterChoice defaultChoice() {
        return new CharacterChoice(races().getFirst(), characterClasses().getFirst(), backgrounds().getFirst());
    }

    /**
     * Checks that {@code choice} names a race, class and background there is.
     *
     * @throws IllegalArgumentException naming the first unknown one and the known ones
     */
    public void check(CharacterChoice choice) {
        find(races, choice.race(), "race");
        find(characterClasses, choice.characterClass(), "characterClass");
        find(backgrounds, choice.background(), "background");
    }

    /** A made character: the player, without an id, and the items it starts with, equipped as it wears them. */
    public record Character(Player player, List<Item> items) {
        public Character {
            items = List.copyOf(items);
        }

        /** This character with the id {@code id}, at {@code position}, played by {@code controller}. */
        public Character placed(String id, Position position, Controller controller) {
            return new Character((Player) player.withPosition(position).withController(controller).<Player>withId(id),
                    items);
        }
    }

    /**
     * A character of {@code choice} named {@code name}, its items with ids, all draws unlogged ({@link Draws#vary}, sd
     * {@link Draws#VARIATION}), from {@code rng} in this order: its mass, speed and radius; its attributes (level
     * drawn as a mob's is, then set to 1.0: every character starts at level 1); its natural weapon; its race's hp
     * per level; its background's skills above 0; then its background's kit ({@link Kit#draw}), each item's id after
     * it. Its hp and max hp are its race's times its toughness factor ({@link Growth#toughenedAtMaking}), its
     * vision and attribute gains its race's, its aptitudes its class's times
     * its race's modifiers ({@link Aptitudes#times}), its actions {@link #ACTIONS}; it is damageable and
     * doesn't overlap, and has no skill points until it levels; what it wears, wields and is protected by follow from
     * the kit ({@link Equipment}).
     *
     * @throws IllegalArgumentException if {@code choice} names a race, class or background there isn't
     */
    public Character make(CharacterChoice choice, String name, RandomGenerator rng) {
        Race race = find(races, choice.race(), "race");
        CharacterClass characterClass = find(characterClasses, choice.characterClass(), "characterClass");
        Background background = find(backgrounds, choice.background(), "background");
        Race.Profile profile = race.profile();
        Player blank = new Player(race.name(), name, profile.category())
                .withCharacter(characterClass.name(), background.name());
        Creature creature = (Creature) blank
                .withMass(varied(rng, profile.mass()))
                .withSpeed(varied(rng, profile.speed()))
                .withRadius(varied(rng, profile.radius()))
                .withVision(profile.vision())
                .withAttributes(profile.attributes().withLevel(1.0))
                .withDamageable(true)
                .withHp(profile.hp())
                .withMaxHp(profile.hp());
        creature = (Creature) new Growth(creature).withAttributes(creature.attributes().vary(rng));
        creature = creature.withBody(profile.body()).withBloodColor(profile.bloodColor())
                .withNaturalWeapon(profile.naturalWeapon().vary(rng))
                .withAttributeGains(profile.attributeGains())
                .withRegeneration(profile.regeneration())
                .withAptitudes(new Aptitudes(characterClass.aptitudes()).times(race.aptitudeModifiers()));
        Creature made = (Creature) new Growth(creature
                .withHpPerLevel(varied(rng, profile.hpPerLevel()))
                .withSkills(new Skills(background.skills()).varied(rng))
                .withActions(ACTIONS)).toughenedAtMaking();
        List<Item> items = Kit.draw(rng, made, background.kit()).stream()
                .map(item -> item.<Item>withId(ResourceKind.ITEM.newId(rng)))
                .toList();
        return new Character((Player) new Equipment(made, items).refreshed(0.0), items);
    }

    private static double varied(RandomGenerator rng, double value) {
        return new Draws(rng).vary(value, Draws.VARIATION).value();
    }

    private static <T> T find(Map<String, T> byName, String name, String key) {
        T found = byName.get(name);
        if (found == null) {
            throw new IllegalArgumentException(key + ": unknown '" + name + "', not one of " + byName.keySet());
        }
        return found;
    }

    private static <T> Map<String, T> byName(List<T> all, Function<T, String> name, String key) {
        if (all.isEmpty()) {
            throw new IllegalArgumentException(key + ": at least one is needed");
        }
        Map<String, T> byName = new LinkedHashMap<>();
        for (T one : all) {
            if (byName.putIfAbsent(name.apply(one), one) != null) {
                throw new IllegalArgumentException(key + ": " + name.apply(one) + " is listed twice");
            }
        }
        return byName;
    }
}
