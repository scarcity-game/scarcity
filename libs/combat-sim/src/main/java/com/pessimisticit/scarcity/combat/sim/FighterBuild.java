package com.pessimisticit.scarcity.combat.sim;

import com.pessimisticit.scarcity.world.model.Controller;
import com.pessimisticit.scarcity.world.model.Creature;
import com.pessimisticit.scarcity.world.model.Entity;
import com.pessimisticit.scarcity.world.model.Growth;
import com.pessimisticit.scarcity.world.model.ItemTemplate;
import com.pessimisticit.scarcity.world.model.Progression;
import com.pessimisticit.scarcity.world.model.character.CharacterChoice;
import com.pessimisticit.scarcity.world.model.character.Characters;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.random.RandomGenerator;

/**
 * The game's character ({@link Characters#make}) at a level, with a loadout and the skill points it spent.
 *
 * @param character the race, class and background it is made of
 * @param level its level (whole: the character level)
 * @param loadout the loadout's name
 * @param items the items it carries, all equipped; null for its background's kit
 * @param points the skill points it spent by then, skill to points, in order
 */
record FighterBuild(CharacterChoice character, double level, String loadout, List<ItemTemplate> items,
        Map<String, Integer> points) implements Combatant {

    private static final Characters CHARACTERS = Characters.standard();

    FighterBuild {
        items = items == null ? null : List.copyOf(items);
        points = Collections.unmodifiableMap(new LinkedHashMap<>(points));
    }

    @Override
    public String name() {
        return character.race() + " " + character.characterClass();
    }

    /**
     * As the game makes and grows a character: made at level 1 ({@link Characters#make}: its values drawn around its
     * race's, its background's skills and kit), then levelled as {@code level-up} levels it for each character level
     * after the first ({@link Growth#levelledUp}: hp, attribute gains, skill points), then its points spent as
     * {@code raise-skill} spends them ({@link Growth#raised}: each times its aptitude), a skill it has not
     * discovered first found at 0, as fighting would. Its gear is the loadout's, made as a kit's is ({@link
     * Gear#loadout}), or its background's kit as drawn. It has no blood (a bleed would only add stains).
     */
    @Override
    public Made make(String id, int firstItem, Controller controller, RandomGenerator rng) {
        Characters.Character made = CHARACTERS.make(character, name(), rng);
        Entity entity = made.player();
        for (int each = 1; each < new Progression(level).characterLevel(); each++) {
            entity = new Growth(entity).levelledUp();
        }
        entity = entity.withAttributes(entity.attributes().withLevel(level));
        for (Map.Entry<String, Integer> spend : points.entrySet()) {
            entity = new Growth(discovered(entity, spend.getKey())).raised(spend.getKey(), spend.getValue());
        }
        Creature creature = ((Creature) entity).withBloodColor(null);
        entity = creature.withController(controller).<Entity>withId(id).withVersion(1);
        Gear gear = items == null ? Gear.of(made.items(), firstItem) : Gear.loadout(items, firstItem, rng);
        return new Made(gear.fitted((Creature) entity), gear);
    }

    private static Entity discovered(Entity entity, String skill) {
        if (entity.skills().containsKey(skill)) {
            return entity;
        }
        Map<String, Double> skills = new LinkedHashMap<>(entity.skills());
        skills.put(skill, 0.0);
        return entity.withSkills(skills);
    }
}
